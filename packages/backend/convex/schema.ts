import { defineSchema, defineTable } from "convex/server";
import { v } from "convex/values";

/** The parts of the data that are synced apart; `SyncSpace` in shared/core. */
export const space = v.union(v.literal("library"), v.literal("passages"), v.literal("record"));

/**
 * The readers' synced data (docs/internals/sync.md). Better Auth keeps the accounts themselves in its own component.
 *
 * The server never reads a row's value: only the apps know what it means, and an older server must not lose what a newer
 * app writes. `user` is the id Better Auth gives, the JWT's subject.
 */
export default defineSchema({
  /** One row of a reader's data. A deleted one stays without its value, so that the other devices learn of it. */
  rows: defineTable({
    user: v.string(),
    space,
    key: v.string(),
    rev: v.number(),
    value: v.optional(v.string()),
  })
    .index("by_key", ["user", "space", "key"])
    .index("by_rev", ["user", "space", "rev"]),

  /**
   * The latest revision of a reader's space. Every push writes it, so two at once are taken one after the other. Its id
   * is the space's epoch: once the data was deleted, revisions begin anew, and a device has to know that its own are of
   * before.
   */
  heads: defineTable({
    user: v.string(),
    space,
    rev: v.number(),
    /** The newest format of the rows an app wrote: an older app has to be updated first. */
    format: v.number(),
    /** Deleted rows count too: they stay in the table. */
    rows: v.number(),
    chars: v.number(),
  }).index("by_user", ["user", "space"]),

  /**
   * What the last push of each device was answered: the phone that lost the answer sends the push again, days later
   * perhaps, and it must not count twice.
   */
  receipts: defineTable({
    user: v.string(),
    space,
    device: v.string(),
    push: v.string(),
    accepted: v.string(),
  }).index("by_device", ["user", "space", "device"]),

  /** A deleted account whose last JWT still has some minutes to live. */
  leavers: defineTable({ user: v.string() }).index("by_user", ["user"]),

  /** What Apple needs to forget an account that signed in inside the iOS app; the web's own is in Better Auth. */
  appleTokens: defineTable({
    user: v.string(),
    clientId: v.string(),
    refreshToken: v.string(),
  }).index("by_user", ["user"]),

  /** A sign-in on its way from the browser back to the app that opened it (phone.ts). */
  returns: defineTable({
    code: v.string(),
    challenge: v.string(),
    token: v.string(),
    expiresAt: v.number(),
  }).index("by_code", ["code"]),

  /**
   * A browser that asked to be reminded (push.ts), of no account: whoever knows the address can only wake that browser.
   * What each of the times is for stays in it.
   */
  browsers: defineTable({
    /** Where its push service takes a message for it. */
    endpoint: v.string(),
    /** The times to wake it at that are still to come, the next one first, in milliseconds. */
    times: v.array(v.number()),
    /** The function that waits for the next one. */
    alarm: v.id("_scheduled_functions"),
    /** How many messages of this plan its push service refused. */
    refused: v.optional(v.number()),
  }).index("by_endpoint", ["endpoint"]),
});
