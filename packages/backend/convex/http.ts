import { httpRouter } from "convex/server";
import { httpAction } from "./_generated/server";
import { authComponent, createAuth } from "./auth";
import { signInTestPage } from "./signInTest";

const http = httpRouter();

authComponent.registerRoutes(http, createAuth, { cors: true });

/** Who the JWT in `Authorization` belongs to: what every sync request will check first. */
http.route({
  path: "/api/me",
  method: "GET",
  handler: httpAction(async (ctx) => {
    // It throws for a token that is not a JWT, and answers null without one: neither is a reader.
    const identity = await ctx.auth.getUserIdentity().catch(() => null);
    if (!identity) return Response.json({ error: "signed-out" }, { status: 401 });
    return Response.json({ id: identity.subject, email: identity.email, name: identity.name });
  }),
});

http.route({ path: "/sign-in-test", method: "GET", handler: signInTestPage });

export default http;
