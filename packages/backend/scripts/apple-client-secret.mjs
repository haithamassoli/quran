/**
 * Prints the client secret Apple asks for on the web: a JWT signed with the team's Sign in with Apple key, good for
 * 180 days (Apple's limit is six months), so run it again before then:
 *
 *   node scripts/apple-client-secret.mjs <key.p8> <key id> <team id> <services id> | pnpm exec convex env set APPLE_CLIENT_SECRET
 */
import { createPrivateKey, sign } from "node:crypto";
import { readFileSync } from "node:fs";

const [keyFile, kid, iss, sub] = process.argv.slice(2);
if (!sub)
  throw new Error("Usage: apple-client-secret.mjs <key.p8> <key id> <team id> <services id>");

const encode = (part) => Buffer.from(JSON.stringify(part)).toString("base64url");
const iat = Math.floor(Date.now() / 1000);
const claims = { iss, iat, exp: iat + 180 * 24 * 60 * 60, aud: "https://appleid.apple.com", sub };
const unsigned = `${encode({ alg: "ES256", kid })}.${encode(claims)}`;
const signature = sign("sha256", Buffer.from(unsigned), {
  key: createPrivateKey(readFileSync(keyFile)),
  dsaEncoding: "ieee-p1363",
});
process.stdout.write(`${unsigned}.${signature.toString("base64url")}`);
