import { httpRouter } from "convex/server";
import { internal } from "./_generated/api";
import { httpAction } from "./_generated/server";
import { keepAppleCode } from "./account";
import { authComponent, createAuth } from "./auth";
import { challengeOf, returnPage } from "./phone";

const http = httpRouter();

authComponent.registerRoutes(http, createAuth, { cors: true });

const signedOut = () => Response.json({ error: "signed-out" }, { status: 401 });

http.route({ path: "/phone/return", method: "GET", handler: returnPage });

/** The app that began a sign-in in the browser comes for its session, with the code and its own secret (phone.ts). */
http.route({
  path: "/phone/session",
  method: "POST",
  handler: httpAction(async (ctx, request) => {
    const { code, secret } = await request.json().catch(() => ({}));
    if (typeof code !== "string" || typeof secret !== "string") return signedOut();
    const challenge = await challengeOf(secret);
    const token = await ctx.runMutation(internal.phone.claim, { code, challenge });
    if (!token) return signedOut();
    const verified = await createAuth(ctx)
      .api.verifyCrossDomainOneTimeToken({ body: { token } })
      .catch(() => null);
    if (!verified) return signedOut();
    return Response.json({ token: verified.session.token, user: verified.user });
  }),
});

/** The code an iPhone's Sign in with Apple gave, kept for the day the reader deletes their account (account.ts). */
http.route({
  path: "/phone/apple-code",
  method: "POST",
  handler: httpAction(async (ctx, request) => {
    // It throws for a token that is not a JWT, and answers null without one: neither is a reader.
    const identity = await ctx.auth.getUserIdentity().catch(() => null);
    if (!identity) return signedOut();
    const { clientId, code } = await request.json().catch(() => ({}));
    if (typeof clientId !== "string" || typeof code !== "string") {
      return Response.json({ error: "invalid" }, { status: 400 });
    }
    return Response.json({ kept: await keepAppleCode(ctx, identity.subject, clientId, code) });
  }),
});

export default http;
