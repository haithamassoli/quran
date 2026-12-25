/**
 * Who is signed in, and what is asked of the server about them (packages/backend/convex/auth.ts), with plain requests:
 * Better Auth's client library would weigh more than the whole section.
 *
 * The session token is kept in localStorage, not in a cookie: the server is on another site, whose cookies browsers
 * refuse. It goes along as `Authorization: Bearer` and is good for a year. The sync itself takes a token of an hour,
 * which stays in memory.
 */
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

/** Calls [notify] when this tab or another one signs in or out. */
export function subscribeAccount(notify: () => void) {
  function stored(event: StorageEvent) {
    if (event.key === null || event.key === accountKey) notify();
  }
  window.addEventListener("storage", stored);
  window.addEventListener(accountKey, notify);
  return () => {
    window.removeEventListener("storage", stored);
    window.removeEventListener(accountKey, notify);
  };
}

/** Long enough for a server that wakes up, and no longer than a reader waits. */
const patience = 30_000;

/** Fetches; one that gets no answer is [AccountError] `offline`. */
export async function reach(url: string, init: RequestInit) {
  try {
    return await fetch(url, {
      ...init,
      credentials: "omit",
      cache: "no-store",
      signal: AbortSignal.timeout(patience),
    });
  } catch {
    throw new AccountError("offline");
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
  return response.json();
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
  if (pass?.session === session && Date.now() < pass.until) return pass.token;
  const { token } = await auth<{ token: string }>("convex/token", undefined, session);
  pass = { session, token, until: Date.now() + (lifetime(token) - 60) * 1000 };
  return token;
}
export function dropSyncToken() {
  pass = undefined;
}

/** In seconds, from the token's own two times: the clock here may be hours off the server's. */
function lifetime(token: string) {
  const claims = token.split(".")[1] ?? "";
  const { exp, iat } = JSON.parse(atob(claims.replaceAll("-", "+").replaceAll("_", "/")));
  return Number(exp) - Number(iat) || 0;
}
