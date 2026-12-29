import { decoded, encoded } from "./encoding";

/**
 * How this server shows a push service who it is (VAPID, RFC 8292): a token signed with the key whose public half the
 * browser subscribed with. `scripts/vapid-keys.mjs` makes the pair.
 */

/**
 * The push services of the browsers. The address comes from whoever asks, without an account, and the server sends a
 * request to it: it must not be made to knock anywhere else.
 */
const services = [
  // Chrome, Edge on Android, Samsung Internet, Opera, Brave.
  /^fcm\.googleapis\.com$/,
  /^jmt17\.google\.com$/,
  /^updates\.push\.services\.mozilla\.com$/,
  /^([a-z0-9-]+\.)?push\.apple\.com$/,
  /^[a-z0-9-]+\.notify\.windows\.com$/,
];

/** Whether [endpoint] is an address of a browser at one of the push services. */
export function pushHost(endpoint: string) {
  if (!URL.canParse(endpoint)) return false;
  const { protocol, hostname, port, username } = new URL(endpoint);
  return (
    protocol === "https:" &&
    !port &&
    !username &&
    services.some((service) => service.test(hostname))
  );
}

const part = (value: object) => encoded(new TextEncoder().encode(JSON.stringify(value)));

function required(name: string) {
  const value = process.env[name];
  if (!value) throw new Error(`${name} is not set on this Convex deployment`);
  return value;
}

/** The `Authorization` header for a message to [endpoint]. A push service takes a token of a day at most. */
export async function permit(endpoint: string) {
  const publicKey = required("VAPID_PUBLIC_KEY");
  // 0x04, then the two halves of the point.
  const point = decoded(publicKey);
  const key = await crypto.subtle.importKey(
    "jwk",
    {
      kty: "EC",
      crv: "P-256",
      x: encoded(point.slice(1, 33)),
      y: encoded(point.slice(33)),
      d: required("VAPID_PRIVATE_KEY"),
    },
    { name: "ECDSA", namedCurve: "P-256" },
    false,
    ["sign"],
  );
  const [site] = required("SITE_URL").split(",");
  const claims = {
    aud: new URL(endpoint).origin,
    exp: Math.floor(Date.now() / 1000) + 12 * 60 * 60,
    // Whom the push service may write to about the messages.
    sub: site,
  };
  const signed = `${part({ typ: "JWT", alg: "ES256" })}.${part(claims)}`;
  const signature = await crypto.subtle.sign(
    { name: "ECDSA", hash: "SHA-256" },
    key,
    new TextEncoder().encode(signed),
  );
  return `vapid t=${signed}.${encoded(new Uint8Array(signature))}, k=${publicKey}`;
}
