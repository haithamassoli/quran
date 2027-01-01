/**
 * Who is signed in, and what is asked of the server about them (packages/backend/convex/auth.ts), with plain requests:
 * Better Auth's client library would weigh more than the whole section.
 *
 * The session token is kept in localStorage, not in a cookie: the server is on another site, whose cookies browsers
 * refuse. It goes along as `Authorization: Bearer` and is good for a year. The sync itself takes a token of an hour,
 * which stays in memory.
 */
import { subscribeTo } from "@/reader/stored";
import { accountKey, beganKey, server } from "./present";

export type Provider = "apple" | "google";

export interface Account {
  /** Absent once the server ended the session: the reader is asked to sign in again, and their data waits here. */
  token?: string;
  user: { id: string; name: string; email: string };
}

/** Why a request came to nothing. `offline` for one that never reached the server. */
export type Trouble = "offline" | "signed-out" | "outdated" | "full" | "taken" | "failed";

export class AccountError extends Error {
  constructor(readonly trouble: Trouble) {
    super(trouble);
  }
}
export const troubleOf = (error: unknown): Trouble =>
  error instanceof AccountError ? error.trouble : "failed";

let read: { text: string | null; account: Account | undefined } = {
  text: null,
  account: undefined,
};

function parsed(text: string | null): Account | undefined {
  try {
    const account: Account | null = JSON.parse(text ?? "null");
    return account?.user?.id ? account : undefined;
  } catch {
    return undefined;
  }
}

/** The account as this browser keeps it; the same object until it changes. */
export function currentAccount(): Account | undefined {
  try {
    const text = localStorage.getItem(accountKey);
    if (text !== read.text) read = { text, account: parsed(text) };
    return read.account;
  } catch {
    return undefined;
  }
}

/** Throws when the browser refuses to store it. */
export function keepAccount(account: Account | undefined) {
  if (account) localStorage.setItem(accountKey, JSON.stringify(account));
  else localStorage.removeItem(accountKey);
  window.dispatchEvent(new Event(accountKey));
}

/** Calls back when this tab or another one signs in or out. */
export const subscribeAccount = subscribeTo(accountKey);

/** Long enough for a server that wakes up, and no longer than a reader waits. */
const patience = 30_000;
/** For a sync, whose answers have up to about a megabyte: a line that never quite falls silent ends all the same. */
const mostPatience = 10 * 60_000;
/** About 128 KB of Arabic. */
const charactersInPatience = 64 * 1024;

interface Answer {
  ok: boolean;
  status: number;
  text: string;
}

/**
 * Fetches the whole answer, and calls [heard] with every part of it. One that does not come, or is cut off on the way, is
 * [AccountError] `offline`.
 */
async function reach(
  url: string,
  init: RequestInit,
  signal = AbortSignal.timeout(patience),
  heard = () => {},
): Promise<Answer> {
  try {
    // With `no-store` Chromium and Firefox also forget the server's leave to be asked from this site (CORS), and ask for
    // it before every sync, a round trip each. A browser takes no answer to a POST from its cache anyway. A GET brings
    // the token of the sync: an old one would be refused, and the session would end with it.
    const cache = init.method === "POST" ? "default" : "no-store";
    const response = await fetch(url, { ...init, credentials: "omit", cache, signal });
    const parts = response.body?.pipeThrough(
      new TransformStream<Uint8Array<ArrayBuffer>, Uint8Array<ArrayBuffer>>({
        transform(part, on) {
          heard();
          on.enqueue(part);
        },
      }),
    );
    return { ok: response.ok, status: response.status, text: await new Response(parts).text() };
  } catch {
    throw new AccountError("offline");
  }
}

/**
 * [reach] for a sync. An answer that is cut off is asked for again from its beginning, so this ends when the line is
 * silent and not after a time of its own; and at once when [session] is no longer the one here.
 *
 * Nothing is heard while the body is on its way, and a browser does not say how far it is: a long one gets more time.
 */
export async function reachSlowly(
  url: string,
  init: RequestInit & { body: string },
  session: string,
): Promise<Answer> {
  const line = new AbortController();
  const end = () => line.abort();
  const sending = Math.floor(init.body.length / charactersInPatience) * patience;
  let silence = setTimeout(end, sending + patience);
  const longest = setTimeout(end, mostPatience);
  const stay = () => {
    if (currentAccount()?.token !== session) end();
  };
  const stop = subscribeAccount(stay);
  // The reader may have left while the token for this was asked for.
  stay();
  try {
    return await reach(url, init, line.signal, () => {
      clearTimeout(silence);
      silence = setTimeout(end, patience);
    });
  } finally {
    clearTimeout(silence);
    clearTimeout(longest);
    stop();
  }
}

/** Asks Better Auth: `POST` with a [body], `GET` without. With a [token] an answer of 401 ends that session here. */
async function auth<T>(path: string, body?: object, token?: string): Promise<T> {
  if (!server) throw new AccountError("failed");
  const response = await reach(`${server.site}/api/auth/${path}`, {
    method: body ? "POST" : "GET",
    headers: {
      ...(body && { "Content-Type": "application/json" }),
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: body && JSON.stringify(body),
    // Signing out may reload the page at once.
    keepalive: path === "sign-out",
  });
  if (response.status === 401 && token) {
    endSession(token);
    throw new AccountError("signed-out");
  }
  if (!response.ok) throw new AccountError(response.status === 409 ? "taken" : "failed");
  return JSON.parse(response.text);
}

/** The server no longer knows [token]. Whose data this is stays known. */
export function endSession(token: string) {
  const account = currentAccount();
  if (account?.token === token) keepAccount({ user: account.user });
}

/**
 * Goes to the provider's page, which comes back to this site (present.ts `takeReturn`). The origin has to be the one
 * the server knows as its `SITE_URL`: it gives the token of the session to no other. [linking] is a sign-in as well,
 * whose account [joinAccount] then adds: only this tab knows the difference.
 */
export async function goToProvider(provider: Provider, linking = false) {
  const { url } = await auth<{ url: string }>("sign-in/social", {
    provider,
    callbackURL: `${location.origin}/?account=in`,
    errorCallbackURL: `${location.origin}/?account=failed`,
  });
  const to = linking ? currentAccount()?.user.id : undefined;
  sessionStorage.setItem(beganKey, JSON.stringify({ at: Date.now(), to }));
  location.assign(url);
}

/** Trades the token the provider's page came back with for the session. */
const claim = (token: string) =>
  auth<{ session: { token: string }; user: Account["user"] }>(
    "cross-domain/one-time-token/verify",
    { token },
  );

/**
 * Adds the provider whose page came back with [token] to the account of the user [to]. It fails as `taken` when that one
 * leads into another account with data of its own, which stays as it is.
 */
export async function joinAccount(token: string, to: string) {
  const { session } = await claim(token);
  try {
    // Another tab may have signed in as someone else meanwhile.
    const account = currentAccount();
    if (account?.user.id !== to || !account.token) throw new AccountError("signed-out");
    await auth("join-account", { token: session.token }, account.token);
  } catch (error) {
    // Nobody would know of the session it leaves.
    await closeSession(session.token);
    throw error;
  }
}

export async function openSession(token: string) {
  const { session, user } = await claim(token);
  const { id, name, email } = user;
  keepAccount({ token: session.token, user: { id, name, email } });
}

/** The providers that lead into this account. */
export async function linkedProviders(token: string) {
  const accounts = await auth<{ providerId: string }[]>("list-accounts", undefined, token);
  return accounts.map(({ providerId }) => providerId);
}

/** Ends the session on the server, if it can be reached: here it is over either way. */
export async function closeSession(token: string | undefined) {
  if (token) await auth("sign-out", {}, token).catch(() => {});
}

export const deleteAccount = (token: string) => auth("delete-user", {}, token);

/** The token the sync goes with, for the session it was made from, until a minute before it ends by this clock. */
let pass: { session: string; token: string; until: number } | undefined;

export async function syncToken(session: string) {
  const held = heldSyncToken(session);
  if (held) return held;
  const { token } = await auth<{ token: string }>("convex/token", undefined, session);
  pass = { session, token, until: Date.now() + (lifetime(token) - 60) * 1000 };
  return token;
}
/** The one that is here already, for a page that cannot wait for another. */
export const heldSyncToken = (session: string) =>
  pass?.session === session && Date.now() < pass.until ? pass.token : undefined;
export function dropSyncToken() {
  pass = undefined;
}

/** In seconds, from the token's own two times: the clock here may be hours off the server's. */
function lifetime(token: string) {
  const claims = token.split(".")[1] ?? "";
  const { exp, iat } = JSON.parse(atob(claims.replaceAll("-", "+").replaceAll("_", "/")));
  return Number(exp) - Number(iat) || 0;
}
