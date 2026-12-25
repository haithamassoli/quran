import { v } from "convex/values";
import { components, internal } from "./_generated/api";
import { type ActionCtx, httpAction, internalMutation } from "./_generated/server";

/**
 * The way back into a phone's app from the provider's page in the browser: Google on an iPhone, Apple on Android, and
 * either where the system has no sign-in of its own.
 *
 * Better Auth ends such a sign-in with a one-time token in the address it returns to. An address of the app's own scheme
 * can be claimed by any app, so that token does not go into it. The page here keeps it and hands the app a code, and
 * the code is worth something only together with the secret of the app that began (PKCE): another app has no secret, and
 * someone who sends a reader their own link never gets the code.
 */
const lifetime = 3 * 60 * 1000;
/** Debug and beta builds are installed beside the released app. */
const schemes = ["aywabayan", "aywabayan-debug", "aywabayan-beta"];

const encoded = (bytes: Uint8Array) =>
  btoa(String.fromCharCode(...bytes))
    .replaceAll("+", "-")
    .replaceAll("/", "_")
    .replaceAll("=", "");

export const keep = internalMutation({
  args: { code: v.string(), challenge: v.string(), token: v.string() },
  returns: v.null(),
  handler: async (ctx, row) => {
    const id = await ctx.db.insert("returns", { ...row, expiresAt: Date.now() + lifetime });
    await ctx.scheduler.runAfter(lifetime, internal.phone.drop, { id });
    return null;
  },
});

export const drop = internalMutation({
  args: { id: v.id("returns") },
  returns: v.null(),
  handler: async (ctx, { id }) => {
    if (await ctx.db.get("returns", id)) await ctx.db.delete("returns", id);
    return null;
  },
});

/** The token for [code], once, and only for the app whose secret has this [challenge]. A wrong one uses the code up. */
export const claim = internalMutation({
  args: { code: v.string(), challenge: v.string() },
  returns: v.union(v.string(), v.null()),
  handler: async (ctx, { code, challenge }) => {
    const row = await ctx.db
      .query("returns")
      .withIndex("by_code", (q) => q.eq("code", code))
      .unique();
    if (!row) return null;
    await ctx.db.delete("returns", row._id);
    return row.challenge === challenge && row.expiresAt > Date.now() ? row.token : null;
  },
});

export async function challengeOf(secret: string) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(secret));
  return encoded(new Uint8Array(digest));
}

/** Whether a sign-in really ended with [token]: anyone can open the page, and nothing is kept for one made up. */
async function given(ctx: ActionCtx, token: string) {
  const kept: { expiresAt: number } | null = await ctx.runQuery(
    components.betterAuth.adapter.findOne,
    {
      model: "verification",
      where: [{ field: "identifier", value: `cross-domain-ott:${token}` }],
    },
  );
  return kept !== null && kept.expiresAt > Date.now();
}

/** `GET /phone/return`: where the provider's sign-in ends, still in the browser. */
export const returnPage = httpAction(async (ctx, request) => {
  const query = new URL(request.url).searchParams;
  const scheme = query.get("scheme") ?? "";
  const challenge = query.get("challenge") ?? "";
  const token = query.get("ott");
  if (!schemes.includes(scheme) || !/^[\w-]{43}$/.test(challenge)) {
    return new Response("Not found", { status: 404 });
  }
  let answer = "error=refused";
  if (token && (await given(ctx, token))) {
    const code = encoded(crypto.getRandomValues(new Uint8Array(32)));
    await ctx.runMutation(internal.phone.keep, { code, challenge, token });
    answer = `code=${code}`;
  }
  const address = `${scheme}://signed-in?${answer}`;
  // Chrome opens an app only from a page the reader touched, when the way here took long: hence the button.
  const page = `<!doctype html><html lang="ar" dir="rtl"><meta charset="utf-8">
<meta name="viewport" content="width=device-width"><title>آي وبيان</title>
<style>body{margin:0;min-height:100vh;display:grid;place-content:center;justify-items:center;gap:24px;
font:18px system-ui;background:#f5efe9;color:#40280d}a{background:#007330;color:#fef9f1;padding:14px 32px;
border-radius:28px;text-decoration:none}@media(prefers-color-scheme:dark){body{background:#19191b;color:#d7dae0}
a{background:#00b8b8;color:#1b1b1d}}</style><p>عُد إلى التطبيق لإكمال الدخول.</p>
<a href="${address}">فتح آي وبيان</a><script>location.replace(${JSON.stringify(address)})</script></html>`;
  return new Response(page, {
    headers: {
      "content-type": "text/html; charset=utf-8",
      "cache-control": "no-store",
      "referrer-policy": "no-referrer",
    },
  });
});
