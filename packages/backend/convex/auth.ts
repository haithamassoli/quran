import { createClient, type GenericCtx } from "@convex-dev/better-auth";
import { convex, crossDomain } from "@convex-dev/better-auth/plugins";
import { betterAuth } from "better-auth/minimal";
import { components } from "./_generated/api";
import type { DataModel } from "./_generated/dataModel";
import authConfig from "./auth.config";

/**
 * Sign-in with Apple and Google for the three apps.
 *
 * The phones get an identity token from the system (Credential Manager, AuthenticationServices) and post it to
 * `/api/auth/sign-in/social`; the web, and Apple on Android, go through the provider's page and come back to
 * `/api/auth/callback/<provider>`. Either way the app then holds a session token, which it sends as a Bearer token to
 * `/api/auth/convex/token` for the short-lived JWT that Convex functions accept. The `convex` plugin does both, so the
 * phones need no Convex SDK.
 */
export const authComponent = createClient<DataModel>(components.betterAuth);

function required(name: string): string {
  const value = process.env[name];
  if (!value) throw new Error(`${name} is not set on this Convex deployment`);
  return value;
}

/** Comma-separated: one entry for each app (web, Android, iOS) and build that may sign in. */
const list = (name: string) => required(name).split(",");

export const createAuth = (ctx: GenericCtx<DataModel>) => {
  const siteUrl = required("SITE_URL");
  const appleServiceId = required("APPLE_SERVICE_ID");
  return betterAuth({
    baseURL: required("CONVEX_SITE_URL"),
    secret: required("BETTER_AUTH_SECRET"),
    // Apple posts its answer from its own origin.
    trustedOrigins: [siteUrl, "https://appleid.apple.com"],
    database: authComponent.adapter(ctx),
    socialProviders: {
      google: {
        // The first is the web client, which also redeems codes; the others only widen whose identity tokens count.
        clientId: list("GOOGLE_CLIENT_IDS"),
        clientSecret: required("GOOGLE_CLIENT_SECRET"),
        prompt: "select_account",
      },
      apple: {
        clientId: appleServiceId,
        // A JWT that Apple accepts for six months at most: scripts/apple-client-secret.mjs makes the next one.
        clientSecret: required("APPLE_CLIENT_SECRET"),
        // An iPhone's identity token names the app, not the Services ID.
        audience: [appleServiceId, ...list("APPLE_BUNDLE_IDS")],
      },
    },
    account: { accountLinking: { enabled: true, trustedProviders: ["google", "apple"] } },
    plugins: [crossDomain({ siteUrl }), convex({ authConfig })],
  });
};
