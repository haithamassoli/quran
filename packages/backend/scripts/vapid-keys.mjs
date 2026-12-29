/**
 * Prints a new pair of keys for the reminders of the site (convex/vapid.ts), as the lines of an .env file:
 *
 *   node scripts/vapid-keys.mjs
 *
 * A browser is subscribed with one public key. With another pair every reader has to open the site once before the next
 * reminder comes, so make it once and keep it.
 */
import { generateKeyPairSync } from "node:crypto";

const { privateKey } = generateKeyPairSync("ec", { namedCurve: "P-256" });
const { x, y, d } = privateKey.export({ format: "jwk" });
const point = Buffer.concat([
  Buffer.of(4),
  Buffer.from(x, "base64url"),
  Buffer.from(y, "base64url"),
]);
console.log(`VAPID_PUBLIC_KEY=${point.toString("base64url")}`);
console.log(`VAPID_PRIVATE_KEY=${d}`);
