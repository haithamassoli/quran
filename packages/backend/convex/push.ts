import { ConvexError, v } from "convex/values";
import { internal } from "./_generated/api";
import type { Doc } from "./_generated/dataModel";
import {
  internalAction,
  internalMutation,
  type MutationCtx,
  mutation,
  type QueryCtx,
} from "./_generated/server";
import { permit, pushHost } from "./vapid";

/**
 * The reminders of the site. A browser cannot wake itself once the site is closed, so it leaves the times here, and
 * its push service carries a message without any content to it at each of them. What the message is about the browser
 * looks up in the plan it kept (apps/web/public/sw.js): neither this server nor the push service learns of it.
 */

/**
 * The site sends no more than this at once, and a new plan each time the reader comes back (reminders/plan.ts). Anyone can
 * call this server: what a day may hold keeps an invented address from costing more than the busiest reader.
 */
const maxTimes = 2500;
const maxPerDay = 100;
const maxEndpoint = 2000;
const minute = 60 * 1000;
const day = 24 * 60 * minute;
/** A little more than the site plans ahead. */
const horizon = 60 * day;

/** The push service holds a message for a browser that is not reachable this long; what is older reminds of nothing. */
const holdSeconds = 60 * 60;
/** After a push service that was busy or down. Later than this the reminder comes too late. */
const retries = [30_000, 120_000];
/**
 * An address refused this often is given up. Not at once: a mistake with the keys refuses every reader, and they come
 * back only with the next plan of their browsers.
 */
const maxRefused = 5;

const find = (ctx: QueryCtx, endpoint: string) =>
  ctx.db
    .query("browsers")
    .withIndex("by_endpoint", (q) => q.eq("endpoint", endpoint))
    .unique();

async function remove(ctx: MutationCtx, browser: Doc<"browsers">) {
  await ctx.scheduler.cancel(browser.alarm);
  await ctx.db.delete("browsers", browser._id);
}

/**
 * Wakes the browser behind [endpoint] at [times], whole minutes, from now on and at no others. Without any it is
 * forgotten. Answers with the time here, as the browser's own clock may be wrong.
 */
export const plan = mutation({
  args: { endpoint: v.string(), times: v.array(v.number()) },
  returns: v.number(),
  handler: async (ctx, { endpoint, times }) => {
    if (endpoint.length > maxEndpoint || !pushHost(endpoint)) throw new ConvexError("unsupported");
    if (times.length > maxTimes) throw new ConvexError("too-many");
    const now = Date.now();
    const coming = [...new Set(times.map((at) => Math.ceil(at / minute) * minute))]
      .filter((at) => at > now && at < now + horizon)
      .sort((a, b) => a - b);
    if (coming.some((at, i) => (coming[i + maxPerDay] ?? Infinity) < at + day))
      throw new ConvexError("too-many");
    const browser = await find(ctx, endpoint);
    if (browser) {
      // Its time came this very moment, and nobody has woken it yet.
      if (browser.times.some((at) => at <= now))
        await ctx.scheduler.runAfter(0, internal.push.send, { endpoint, attempt: 0 });
      await remove(ctx, browser);
    }
    const [next] = coming;
    if (next === undefined) return now;
    const alarm = await ctx.scheduler.runAt(next, internal.push.wake, { endpoint });
    await ctx.db.insert("browsers", { endpoint, times: coming, alarm });
    return now;
  },
});

/**
 * One of the times has come. The next is set here and not once the message is out: a push service that fails must not
 * end the reminders. Several that passed while the server was down are one message.
 */
export const wake = internalMutation({
  args: { endpoint: v.string() },
  returns: v.null(),
  handler: async (ctx, { endpoint }) => {
    const browser = await find(ctx, endpoint);
    if (!browser) return null;
    const now = Date.now();
    const times = browser.times.filter((at) => at > now);
    await ctx.scheduler.runAfter(0, internal.push.send, { endpoint, attempt: 0 });
    const [next] = times;
    // The plan ran out. The reader's next visit brings another.
    if (next === undefined) await ctx.db.delete("browsers", browser._id);
    else {
      const alarm = await ctx.scheduler.runAt(next, internal.push.wake, { endpoint });
      await ctx.db.patch("browsers", browser._id, { times, alarm });
    }
    return null;
  },
});

/** Its push service refused a message for the browser, which may be the fault of the keys or of the address. */
export const refuse = internalMutation({
  args: { endpoint: v.string() },
  returns: v.null(),
  handler: async (ctx, { endpoint }) => {
    const browser = await find(ctx, endpoint);
    if (!browser) return null;
    const refused = (browser.refused ?? 0) + 1;
    if (refused >= maxRefused) await remove(ctx, browser);
    else await ctx.db.patch("browsers", browser._id, { refused });
    return null;
  },
});

export const forget = internalMutation({
  args: { endpoint: v.string() },
  returns: v.null(),
  handler: async (ctx, { endpoint }) => {
    const browser = await find(ctx, endpoint);
    if (browser) await remove(ctx, browser);
    return null;
  },
});

export const send = internalAction({
  args: { endpoint: v.string(), attempt: v.number() },
  returns: v.null(),
  handler: async (ctx, { endpoint, attempt }) => {
    let status = 0;
    const permission = await permit(endpoint);
    try {
      const answer = await fetch(endpoint, {
        method: "POST",
        headers: {
          Authorization: permission,
          TTL: `${holdSeconds}`,
          Urgency: "high",
          // Of several that wait for a browser that was away, the push service keeps the last.
          Topic: "reminder",
        },
        // An address that leads elsewhere is not that of a push service.
        redirect: "manual",
      });
      status = answer.status;
    } catch (error) {
      console.error("A push service could not be reached", new URL(endpoint).host, error);
    }
    if (status === 404 || status === 410) {
      // The reader took the permission back, or the browser has another address by now.
      await ctx.runMutation(internal.push.forget, { endpoint });
    } else if (status === 0 || status === 429 || status >= 500) {
      const wait = retries[attempt];
      if (wait !== undefined)
        await ctx.scheduler.runAfter(wait, internal.push.send, { endpoint, attempt: attempt + 1 });
    } else if (status >= 300) {
      console.error("A push service refused a message", new URL(endpoint).host, status);
      await ctx.runMutation(internal.push.refuse, { endpoint });
    }
    return null;
  },
});
