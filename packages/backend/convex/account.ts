import { v } from "convex/values";
import { components, internal } from "./_generated/api";
import {
  type ActionCtx,
  internalMutation,
  internalQuery,
  type MutationCtx,
} from "./_generated/server";

const apple = "https://appleid.apple.com/auth";
const batch = 500;
/** What one function reads and deletes, well under the 16 MB it may: a row holds up to 300,000 characters. */
const batchChars = 2 * 1024 * 1024;
/** Longer than a JWT lives (auth.ts). */
const leaving = 2 * 60 * 60 * 1000;

/**
 * Everything of an account but the account itself, which Better Auth deletes once this returned (`deleteUser` in
 * auth.ts). Apple requires that an app which lets a reader delete their account also gives up its access there.
 */
export async function leave(ctx: ActionCtx, user: string) {
  await revokeApple(ctx, user);
  await ctx.runMutation(internal.account.wipe, { user });
}

/** The data goes a batch at a time: a function may only write so much. */
export const wipe = internalMutation({
  args: { user: v.string() },
  returns: v.null(),
  handler: async (ctx, { user }) => {
    await markLeaver(ctx, user);
    const heads = await ctx.db
      .query("heads")
      .withIndex("by_user", (q) => q.eq("user", user))
      .collect();
    for (const head of heads) await ctx.db.delete("heads", head._id);
    const tokens = await ctx.db
      .query("appleTokens")
      .withIndex("by_user", (q) => q.eq("user", user))
      .take(batch);
    for (const token of tokens) await ctx.db.delete("appleTokens", token._id);
    const receipts = await ctx.db
      .query("receipts")
      .withIndex("by_device", (q) => q.eq("user", user))
      .take(batch);
    for (const receipt of receipts) await ctx.db.delete("receipts", receipt._id);
    let count = 0;
    let chars = 0;
    const rows = ctx.db.query("rows").withIndex("by_key", (q) => q.eq("user", user));
    for await (const row of rows) {
      await ctx.db.delete("rows", row._id);
      count += 1;
      chars += row.value?.length ?? 0;
      if (count < batch && chars < batchChars) continue;
      await ctx.scheduler.runAfter(0, internal.account.wipe, { user });
      break;
    }
    return null;
  },
});

/** Its JWT outlives the account: until then nothing may begin its data anew. */
async function markLeaver(ctx: MutationCtx, user: string) {
  const left = await ctx.db
    .query("leavers")
    .withIndex("by_user", (q) => q.eq("user", user))
    .first();
  if (left) return;
  const id = await ctx.db.insert("leavers", { user });
  await ctx.scheduler.runAfter(leaving, internal.account.forget, { id });
}

/** The account [from] goes up in [to] (join.ts); false when it has data of its own, which is then left alone. */
export const absorb = internalMutation({
  args: { from: v.string(), to: v.string() },
  returns: v.boolean(),
  handler: async (ctx, { from, to }) => {
    const head = await ctx.db
      .query("heads")
      .withIndex("by_user", (q) => q.eq("user", from))
      .first();
    if (head) return false;
    await markLeaver(ctx, from);
    const tokens = await ctx.db
      .query("appleTokens")
      .withIndex("by_user", (q) => q.eq("user", from))
      .take(batch);
    for (const token of tokens) await ctx.db.patch("appleTokens", token._id, { user: to });
    return true;
  },
});

export const forget = internalMutation({
  args: { id: v.id("leavers") },
  returns: v.null(),
  handler: async (ctx, { id }) => {
    await ctx.db.delete("leavers", id);
    return null;
  },
});

export const keepAppleToken = internalMutation({
  args: { user: v.string(), clientId: v.string(), refreshToken: v.string() },
  returns: v.null(),
  handler: async (ctx, token) => {
    const before = await ctx.db
      .query("appleTokens")
      .withIndex("by_user", (q) => q.eq("user", token.user))
      .take(batch);
    for (const old of before) {
      if (old.clientId === token.clientId) await ctx.db.delete("appleTokens", old._id);
    }
    await ctx.db.insert("appleTokens", token);
    return null;
  },
});

export const appleTokens = internalQuery({
  args: { user: v.string() },
  returns: v.array(v.object({ clientId: v.string(), refreshToken: v.string() })),
  handler: async (ctx, { user }) => {
    const tokens = await ctx.db
      .query("appleTokens")
      .withIndex("by_user", (q) => q.eq("user", user))
      .take(batch);
    return tokens.map(({ clientId, refreshToken }) => ({ clientId, refreshToken }));
  },
});

/**
 * The secret this server signs in to Apple with as [clientId]. An iPhone's code belongs to the app and the web's to the
 * Services ID, and Apple wants a secret made for the same one: `APPLE_BUNDLE_SECRETS` is `bundle=secret`, by commas.
 */
function appleSecret(clientId: string) {
  if (clientId === process.env.APPLE_SERVICE_ID) return process.env.APPLE_CLIENT_SECRET;
  const secrets = (process.env.APPLE_BUNDLE_SECRETS ?? "").split(",");
  return secrets.find((entry) => entry.startsWith(`${clientId}=`))?.slice(clientId.length + 1);
}

const form = (fields: Record<string, string>) => ({
  method: "POST",
  headers: { "content-type": "application/x-www-form-urlencoded" },
  body: new URLSearchParams(fields).toString(),
});

/** Trades the code an iPhone got beside its identity token for the token that can later be revoked. */
export async function keepAppleCode(ctx: ActionCtx, user: string, clientId: string, code: string) {
  const secret = appleSecret(clientId);
  if (!secret) return false;
  const asked = form({
    client_id: clientId,
    client_secret: secret,
    code,
    grant_type: "authorization_code",
  });
  const answer = await fetch(`${apple}/token`, asked);
  // Apple itself failing: the app tries again, for as long as the code is good.
  if (answer.status >= 500) throw new Error(`Apple answered ${answer.status}`);
  if (!answer.ok) return false;
  const { refresh_token: refreshToken }: { refresh_token?: string } = await answer.json();
  if (!refreshToken) return false;
  await ctx.runMutation(internal.account.keepAppleToken, { user, clientId, refreshToken });
  return true;
}

/** A failure is logged and the deletion goes on: the reader asked for their data to go, whatever Apple answers. */
async function revokeApple(ctx: ActionCtx, user: string) {
  const inApp = await ctx.runQuery(internal.account.appleTokens, { user });
  const accounts: { page: { refreshToken?: string | null }[] } = await ctx.runQuery(
    components.betterAuth.adapter.findMany,
    {
      model: "account",
      where: [
        { field: "userId", value: user },
        { field: "providerId", value: "apple" },
      ],
      paginationOpts: { cursor: null, numItems: 10 },
    },
  );
  const onWeb = accounts.page.flatMap(({ refreshToken }) =>
    refreshToken ? [{ clientId: process.env.APPLE_SERVICE_ID ?? "", refreshToken }] : [],
  );
  for (const { clientId, refreshToken } of [...inApp, ...onWeb]) {
    const secret = appleSecret(clientId);
    if (!secret) continue;
    try {
      const answer = await fetch(
        `${apple}/revoke`,
        form({
          client_id: clientId,
          client_secret: secret,
          token: refreshToken,
          token_type_hint: "refresh_token",
        }),
      );
      if (!answer.ok) console.error("Apple did not revoke a token", answer.status);
    } catch (error) {
      console.error("Apple could not be reached to revoke a token", error);
    }
  }
}
