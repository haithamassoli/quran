import { createClient, type GenericCtx } from "@convex-dev/better-auth";
import { convex, crossDomain } from "@convex-dev/better-auth/plugins";
import { requireActionCtx } from "@convex-dev/better-auth/utils";
import { betterAuth } from "better-auth/minimal";
import { components, internal } from "./_generated/api";
import type { DataModel } from "./_generated/dataModel";
import { leave } from "./account";
import authConfig from "./auth.config";
import { join } from "./join";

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

const hour = 60 * 60;
const day = 24 * hour;

/** Comma-separated: an entry for each app (web, Android, iOS), build or address of the site that may sign in. */
const list = (name: string) => required(name).split(",");

export const createAuth = (ctx: GenericCtx<DataModel>) => {
  // The first is where a sign-in without an address of its own returns to. A development deployment also has localhost.
  const origins = list("SITE_URL");
  const [siteUrl = ""] = origins;
  const appleServiceId = required("APPLE_SERVICE_ID");
  return betterAuth({
    baseURL: required("CONVEX_SITE_URL"),
    secret: required("BETTER_AUTH_SECRET"),
    // Apple posts its answer from its own origin; a phone's sign-in in the browser ends on a page here (phone.ts).
    trustedOrigins: [...origins, "https://appleid.apple.com", required("CONVEX_SITE_URL")],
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
    // A phone that is opened twice a year stays signed in, and a deletion is confirmed in the app rather than by a
    // sign-in of the same day, which `freshAge` would ask for.
    session: { expiresIn: 365 * day, updateAge: day, freshAge: 0 },
    // In the database: a function has no memory of the request before. Synced data has its own limits (sync.ts).
    rateLimit: { enabled: true, storage: "database", window: 60, max: 100 },
    user: {
      deleteUser: { enabled: true, beforeDelete: ({ id }) => leave(requireActionCtx(ctx), id) },
    },
    // What a provider sends and nothing here uses: the address of the reader's picture, also inside Google's identity
    // token. Of the tokens only Apple's refresh token stays, which takes back its access when the account is deleted.
    databaseHooks: {
      user: {
        create: { before: async () => ({ data: { image: null } }) },
        update: { before: async () => ({ data: { image: null } }) },
      },
      account: {
        create: { before: async () => ({ data: { idToken: null, accessToken: null } }) },
        update: { before: async () => ({ data: { idToken: null, accessToken: null } }) },
      },
    },
    account: {
      accountLinking: {
        enabled: true,
        trustedProviders: ["google", "apple"],
        // «ربط» is asked for while signed in, and Apple's hidden address never is the one of Google (join.ts).
        allowDifferentEmails: true,
      },
    },
    plugins: [
      crossDomain({ siteUrl }),
      convex({ authConfig, jwt: { expirationSeconds: hour } }),
      join((from, to) => requireActionCtx(ctx).runMutation(internal.account.absorb, { from, to })),
    ],
  });
};
