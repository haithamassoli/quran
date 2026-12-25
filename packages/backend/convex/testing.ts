import { v } from "convex/values";
import { components } from "./_generated/api";
import { internalMutation } from "./_generated/server";

/**
 * A session for a made-up reader, so that a test can go through the apps and the sync without a Google or Apple account.
 * Internal, so only `npx convex run` with the deployment's own key reaches it, and refused where `SIGN_IN_TEST` is not
 * set, which is every deployment readers use.
 */
export const session = internalMutation({
  args: { name: v.string() },
  returns: v.string(),
  handler: async (ctx, { name }) => {
    if (process.env.SIGN_IN_TEST !== "1") throw new Error("Not a test deployment");
    const now = Date.now();
    const email = `${name}@test.invalid`;
    const create = components.betterAuth.adapter.create;
    const existing: { _id: string } | null = await ctx.runQuery(
      components.betterAuth.adapter.findOne,
      { model: "user", where: [{ field: "email", value: email }] },
    );
    const user: { _id: string } =
      existing ??
      (await ctx.runMutation(create, {
        input: {
          model: "user",
          data: { name, email, emailVerified: true, createdAt: now, updatedAt: now },
        },
      }));
    if (!existing) {
      await ctx.runMutation(create, {
        input: {
          model: "account",
          data: {
            accountId: name,
            providerId: "google",
            userId: user._id,
            createdAt: now,
            updatedAt: now,
          },
        },
      });
    }
    const token = `test-${crypto.randomUUID()}`;
    await ctx.runMutation(create, {
      input: {
        model: "session",
        data: {
          token,
          userId: user._id,
          expiresAt: now + 24 * 60 * 60 * 1000,
          createdAt: now,
          updatedAt: now,
        },
      },
    });
    return token;
  },
});
