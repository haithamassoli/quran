import { ConvexError, v } from "convex/values";
import type { Doc } from "./_generated/dataModel";
import { type MutationCtx, mutation } from "./_generated/server";
import { space } from "./schema";

/** In characters. The apps take a text of 100,000 (`BackupLimits.MAX_TEXT`), and a document here holds 1 MB. */
const maxValue = 300_000;
const maxKey = 200;
const maxBatch = 300;
/** For each space of an account, deleted rows included: far beyond what a reader makes in years, and what one may cost. */
const maxRows = 30_000;
const maxChars = 12 * 1024 * 1024;
/** An answer's share, well under the 16 MB a function may return and quick on a phone's connection. */
const answerRows = 500;
const answerChars = 512 * 1024;
/** A device that forgot its state goes on as a new one, so there are more of these than devices. */
const keptReceipts = 50;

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
  /** Which data [cursor] and the revisions are of: what the device was last answered. */
  epoch: v.optional(v.union(v.null(), v.string())),
  push: v.optional(
    v.union(v.null(), v.object({ id: v.string(), device: v.string(), rows: v.array(change) })),
  ),
});
type Push = { id: string; device: string; rows: (typeof change.type)[] };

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
 * Each space is answered for itself. One over its limit takes nothing and says so (`limit`), and the others go on.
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
      const known = wanted.epoch ?? undefined;
      if (known !== head?._id && (known !== undefined || wanted.cursor > 0)) {
        // The device kept up with data that was deleted since. Its revisions may be the numbers of other rows by now.
        answers.push({
          space: wanted.space,
          accepted: {},
          rows: [],
          cursor: 0,
          more: true,
          epoch: head?._id,
          restart: true,
        });
        continue;
      }
      const { accepted, refused, rev, epoch, limit }: Taken = wanted.push?.rows.length
        ? await take(ctx, { user, space: wanted.space, head, format, push: wanted.push })
        : { ...nothing, rev: head?.rev ?? 0, epoch: head?._id };
      const news = await since(ctx, user, wanted.space, wanted.cursor, accepted);
      const listed = new Set(news.rows.map((row) => row.key));
      answers.push({
        space: wanted.space,
        accepted,
        rows: [...news.rows, ...refused.filter((row) => !listed.has(row.key))],
        cursor: news.end ?? rev,
        more: news.end !== undefined,
        epoch,
        limit,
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

interface Taken {
  accepted: Record<string, number>;
  /** The rows that changed since, as they are here. */
  refused: Row[];
  rev: number;
  epoch?: string;
  limit?: "full" | "too-large";
}
const nothing = { accepted: {}, refused: [] };

/**
 * Takes a push, whole but for the rows that changed since: over a limit nothing of it is written. The device goes on
 * without it, and tries again another time.
 */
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
    push: Push;
  },
): Promise<Taken> {
  const before = await ctx.db
    .query("receipts")
    .withIndex("by_device", (q) => q.eq("user", user).eq("space", space).eq("device", push.device))
    .unique();
  if (before?.push === push.id) {
    const accepted: Record<string, number> = JSON.parse(before.accepted);
    // What was refused then may have changed again: it is given as it is now.
    const others = push.rows.filter(({ key }) => !(key in accepted));
    const refused = await Promise.all(others.map(({ key }) => find(ctx, user, space, key)));
    return {
      accepted,
      refused: refused.flatMap((row) => (row ? [shown(row)] : [])),
      rev: head?.rev ?? 0,
      epoch: head?._id,
    };
  }
  if (!head) {
    const left = await ctx.db
      .query("leavers")
      .withIndex("by_user", (q) => q.eq("user", user))
      .first();
    if (left) throw new ConvexError("signed-out");
  }
  let { rev, rows, chars } = head ?? { rev: 0, rows: 0, chars: 0 };
  const stays = { ...nothing, rev, epoch: head?._id };
  if (tooLarge(push)) return { ...stays, limit: "too-large" };
  const fits: { change: Push["rows"][number]; row: Doc<"rows"> | null }[] = [];
  const refused: Row[] = [];
  // A key twice would pass for two rows; the first is the one an app means, for it sends each once.
  const changes = new Map(push.rows.toReversed().map((change) => [change.key, change]));
  for (const change of changes.values()) {
    const row = await find(ctx, user, space, change.key);
    if (row && row.rev !== change.base) {
      refused.push(shown(row));
      continue;
    }
    fits.push({ change, row });
    rows += row ? 0 : 1;
    chars += (change.value?.length ?? 0) - (row?.value?.length ?? 0);
  }
  // Taking away is always allowed: it is the way back under the limit.
  const grew = chars > (head?.chars ?? 0) || rows > (head?.rows ?? 0);
  if (grew && (rows > maxRows || chars > maxChars)) return { ...stays, limit: "full" };
  const accepted: Record<string, number> = {};
  for (const { change, row } of fits) {
    rev += 1;
    const next = { rev, value: change.value ?? undefined };
    if (row) await ctx.db.patch("rows", row._id, next);
    else await ctx.db.insert("rows", { user, space, key: change.key, ...next });
    accepted[change.key] = rev;
  }
  const next = { rev, rows, chars, format: Math.max(format, head?.format ?? 0) };
  if (head) await ctx.db.patch("heads", head._id, next);
  const epoch = head?._id ?? (await ctx.db.insert("heads", { user, space, ...next }));
  // A device sends its next push only once it has the answer to the last.
  if (before) await ctx.db.delete("receipts", before._id);
  const { id, device } = push;
  await ctx.db.insert("receipts", {
    user,
    space,
    device,
    push: id,
    accepted: JSON.stringify(accepted),
  });
  await forgetOldReceipts(ctx, user, space);
  return { accepted, refused, rev, epoch };
}

const tooLarge = ({ id, device, rows }: Push) =>
  rows.length > maxBatch ||
  [id, device, ...rows.map(({ key }) => key)].some((name) => name.length > maxKey) ||
  rows.some(({ value }) => (value?.length ?? 0) > maxValue);

function find(ctx: MutationCtx, user: string, space: Space, key: string) {
  return ctx.db
    .query("rows")
    .withIndex("by_key", (q) => q.eq("user", user).eq("space", space).eq("key", key))
    .unique();
}

/** An account has a handful of devices; the ones that pushed longest ago are gone, or were met anew. */
async function forgetOldReceipts(ctx: MutationCtx, user: string, space: Space) {
  const all = await ctx.db
    .query("receipts")
    .withIndex("by_device", (q) => q.eq("user", user).eq("space", space))
    .take(keptReceipts * 2);
  const old = all.toSorted((a, b) => b._creationTime - a._creationTime).slice(keptReceipts);
  for (const receipt of old) await ctx.db.delete("receipts", receipt._id);
}
