import { ConvexError, v } from "convex/values";
import type { Doc } from "./_generated/dataModel";
import { type MutationCtx, mutation } from "./_generated/server";
import { space } from "./schema";

/** In characters. The apps take a text of 100,000 (`BackupLimits.MAX_TEXT`), and a document here holds 1 MB. */
const maxValue = 300_000;
const maxKey = 200;
const maxBatch = 300;
/** For each space of an account: far beyond what a reader makes in years, and what one account may cost. */
const maxRows = 30_000;
const maxChars = 12 * 1024 * 1024;
/** An answer's share, well under the 16 MB a function may return and quick on a phone's connection. */
const answerRows = 500;
const answerChars = 512 * 1024;
const keptReceipts = 20;

const change = v.object({
  key: v.string(),
  /** The revision the change began from, 0 for a row the device never saw. */
  base: v.number(),
  /** Left out for a deleted row. */
  value: v.optional(v.union(v.string(), v.null())),
});

const request = v.object({
  space,
  cursor: v.number(),
  push: v.optional(v.union(v.null(), v.object({ id: v.string(), rows: v.array(change) }))),
});

interface Row {
  key: string;
  rev: number;
  value: string | null;
}

const shown = ({ key, rev, value }: Doc<"rows">): Row => ({ key, rev, value: value ?? null });

/**
 * One exchange of a device with its reader's account: it takes what the device changed, and answers with what changed
 * since the device last asked.
 *
 * A change is taken only when it began from the row as it is now. The others come back as they are here, for the device
 * to merge: the merge needs to know what the data means, and only the apps do (`shared/core/sync`).
 *
 * The answer is a JSON text rather than a value: Convex gives every number as a float, and an object's keys as names.
 */
export const exchange = mutation({
  args: { format: v.number(), spaces: v.array(request) },
  returns: v.string(),
  handler: async (ctx, { format, spaces }) => {
    const identity = await ctx.auth.getUserIdentity();
    if (!identity) throw new ConvexError("signed-out");
    const user = identity.subject;
    const answers = [];
    for (const wanted of spaces.slice(0, 3)) {
      const head = await ctx.db
        .query("heads")
        .withIndex("by_user", (q) => q.eq("user", user).eq("space", wanted.space))
        .unique();
      if (head && head.format > format) throw new ConvexError("outdated");
      const { accepted, refused, rev } = wanted.push?.rows.length
        ? await take(ctx, { user, space: wanted.space, head, format, push: wanted.push })
        : { accepted: {}, refused: [], rev: head?.rev ?? 0 };
      const news = await since(ctx, user, wanted.space, wanted.cursor, accepted);
      const listed = new Set(news.rows.map((row) => row.key));
      answers.push({
        space: wanted.space,
        accepted,
        rows: [...news.rows, ...refused.filter((row) => !listed.has(row.key))],
        cursor: news.end ?? Math.max(rev, wanted.cursor),
        more: news.end !== undefined,
      });
    }
    return JSON.stringify(answers);
  },
});

type Space = Doc<"heads">["space"];

/** The rows changed after [cursor], without those just [accepted]; [end] is where the next answer goes on from. */
async function since(
  ctx: MutationCtx,
  user: string,
  space: Space,
  cursor: number,
  accepted: Record<string, number>,
) {
  const rows: Row[] = [];
  let chars = 0;
  const changed = ctx.db
    .query("rows")
    .withIndex("by_rev", (q) => q.eq("user", user).eq("space", space).gt("rev", cursor));
  for await (const row of changed) {
    if (accepted[row.key] === row.rev) continue;
    const last = rows.at(-1);
    if (last && (rows.length >= answerRows || chars >= answerChars)) return { rows, end: last.rev };
    rows.push(shown(row));
    chars += row.key.length + (row.value?.length ?? 0);
  }
  return { rows };
}

async function take(
  ctx: MutationCtx,
  {
    user,
    space,
    head,
    format,
    push,
  }: {
    user: string;
    space: Space;
    head: Doc<"heads"> | null;
    format: number;
    push: { id: string; rows: (typeof change.type)[] };
  },
) {
  const before = await ctx.db
    .query("receipts")
    .withIndex("by_push", (q) => q.eq("user", user).eq("space", space).eq("push", push.id))
    .unique();
  if (before) {
    const accepted: Record<string, number> = JSON.parse(before.accepted);
    // What was refused then may have changed again: it is given as it is now.
    const others = push.rows.filter(({ key }) => !(key in accepted));
    const refused = await Promise.all(others.map(({ key }) => find(ctx, user, space, key)));
    return {
      accepted,
      refused: refused.flatMap((row) => (row ? [shown(row)] : [])),
      rev: head?.rev ?? 0,
    };
  }
  if (!head) {
    const left = await ctx.db
      .query("leavers")
      .withIndex("by_user", (q) => q.eq("user", user))
      .first();
    if (left) throw new ConvexError("signed-out");
  }
  if (push.rows.length > maxBatch || push.id.length > maxKey) throw new ConvexError("too-large");
  let { rev, rows, chars } = head ?? { rev: 0, rows: 0, chars: 0 };
  const accepted: Record<string, number> = {};
  const refused: Row[] = [];
  for (const { key, base, value } of push.rows) {
    if (key.length > maxKey || (value?.length ?? 0) > maxValue) throw new ConvexError("too-large");
    const row = await find(ctx, user, space, key);
    if (row && row.rev !== base) {
      refused.push(shown(row));
      continue;
    }
    rev += 1;
    const next = { rev, value: value ?? undefined };
    if (row) await ctx.db.patch("rows", row._id, next);
    else await ctx.db.insert("rows", { user, space, key, ...next });
    rows += row ? 0 : 1;
    chars += (value?.length ?? 0) - (row?.value?.length ?? 0);
    accepted[key] = rev;
  }
  // Taking away is always allowed: it is the way back under the limit.
  const grew = chars > (head?.chars ?? 0) || rows > (head?.rows ?? 0);
  if (grew && (rows > maxRows || chars > maxChars)) throw new ConvexError("full");
  const next = { rev, rows, chars, format: Math.max(format, head?.format ?? 0) };
  if (head) await ctx.db.patch("heads", head._id, next);
  else await ctx.db.insert("heads", { user, space, ...next });
  await ctx.db.insert("receipts", {
    user,
    space,
    push: push.id,
    accepted: JSON.stringify(accepted),
  });
  await forgetOldReceipts(ctx, user, space);
  return { accepted, refused, rev };
}

function find(ctx: MutationCtx, user: string, space: Space, key: string) {
  return ctx.db
    .query("rows")
    .withIndex("by_key", (q) => q.eq("user", user).eq("space", space).eq("key", key))
    .unique();
}

/** A device asks again about its last push only, and an account has a handful of devices. */
async function forgetOldReceipts(ctx: MutationCtx, user: string, space: Space) {
  const all = await ctx.db
    .query("receipts")
    .withIndex("by_push", (q) => q.eq("user", user).eq("space", space))
    .take(keptReceipts * 2);
  const old = all.toSorted((a, b) => b._creationTime - a._creationTime).slice(keptReceipts);
  for (const receipt of old) await ctx.db.delete("receipts", receipt._id);
}
