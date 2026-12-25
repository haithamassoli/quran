import type { BetterAuthPlugin } from "better-auth";
import {
  APIError,
  createAuthEndpoint,
  createAuthMiddleware,
  sessionMiddleware,
} from "better-auth/api";
import { z } from "zod";

/**
 * Adding Google or Apple to the account signed in to, by way of the provider's page: the app signs in there as anyone
 * does, comes back with a session, and brings it here together with its own.
 *
 * Better Auth's own way (`/link-social`) gives an address that adds whoever signs in there to the account that asked for
 * it. Someone could send theirs to a reader, whose Google account would then lead into the sender's: from then on the
 * reader's notes would go there. Here both sessions have to be in one hand. `/link-social` stays for the token a phone's
 * own sheet gives, which goes through no address.
 *
 * @param absorb gives up the data of the account `from` for `to`; false when `from` has any, and is left as it was.
 */
export const join = (absorb: (from: string, to: string) => Promise<boolean>) =>
  ({
    id: "join",
    hooks: {
      before: [
        {
          matcher: ({ path, body }) => path === "/link-social" && !body?.idToken,
          handler: createAuthMiddleware(async () => {
            throw new APIError("BAD_REQUEST", { message: "Sign in and join instead" });
          }),
        },
      ],
    },
    endpoints: {
      joinAccount: createAuthEndpoint(
        "/join-account",
        { method: "POST", body: z.object({ token: z.string() }), use: [sessionMiddleware] },
        async (ctx) => {
          const adapter = ctx.context.internalAdapter;
          const to = ctx.context.session.user.id;
          const other = await adapter.findSession(ctx.body.token);
          // Not 401, which the apps take for the end of their own session.
          if (!other || new Date(other.session.expiresAt) < new Date()) {
            throw new APIError("BAD_REQUEST", { message: "Unknown session" });
          }
          const from = other.user.id;
          if (from === to) {
            // The provider led here already. The session it gave has served.
            if (other.session.token !== ctx.context.session.session.token) {
              await adapter.deleteSession(other.session.token);
            }
            return ctx.json({ joined: true });
          }
          if (!(await absorb(from, to))) {
            await adapter.deleteSession(other.session.token);
            throw new APIError("CONFLICT", { message: "The other account has data" });
          }
          for (const { id } of await adapter.findAccounts(from)) {
            await adapter.updateAccount(id, { userId: to });
          }
          await adapter.deleteUser(from);
          return ctx.json({ joined: true });
        },
      ),
    },
  }) satisfies BetterAuthPlugin;
