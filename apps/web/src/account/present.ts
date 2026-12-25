/**
 * What the reader knows of the account before any of its code loads (features.ts `loadAccount`): whether this site has
 * accounts, whether someone is signed in here, and whether the page was opened by a sign-in coming back. The rest
 * brings the Kotlin core, which a reader without an account never pays for.
 */

const trimmed = (url: string | undefined) => (url || undefined)?.replace(/\/+$/, "");
// Read here rather than through env.ts, which checks them: its Zod schema is no part of the page's JavaScript.
const cloud = trimmed(process.env.NEXT_PUBLIC_CONVEX_URL);
const site = trimmed(process.env.NEXT_PUBLIC_CONVEX_SITE_URL);
/** The server of the accounts (packages/backend); `undefined` where the build names none, and nothing is asked then. */
export const server = cloud && site ? { cloud, site } : undefined;

export const accountKey = "aywabayan.account";
/** In this tab only: it began a sign-in, or linking a provider. */
export const beganKey = "aywabayan.sign-in";
/** In this tab only: open the section of the account once the reader has reloaded. */
export const reopenKey = "aywabayan.account.open";

/** Whether the reader ever signed in here and has not signed out; a session that ended is still theirs. */
export function hasAccount() {
  try {
    return server !== undefined && localStorage.getItem(accountKey) !== null;
  } catch {
    return false;
  }
}

/** Why the page opens on the section of the account. */
export type Return =
  /** The provider's page gave a token that is good once, for the session. */
  | { by: "in"; token: string }
  | { by: "linked" }
  /** The reader turned back at the provider's page, or it refused. */
  | { by: "failed"; what: Refused }
  /** A link to the section, or a reload that has to come back to it. */
  | { by: "open" };

/** What came to nothing at the provider's page. `taken`: the provider already leads into another account. */
export type Refused = "sign-in" | "linking" | "taken";

/** How long a sign-in may take at the provider's page: the server forgets it after ten minutes as well. */
const patience = 10 * 60 * 1000;

function began(): { linking: boolean } | undefined {
  const { at, linking } = JSON.parse(sessionStorage.getItem(beganKey) ?? "{}");
  sessionStorage.removeItem(beganKey);
  return Date.now() - at < patience ? { linking: linking === true } : undefined;
}

const refused = (linking: boolean, error: string | null): Refused =>
  error === "account_already_linked_to_different_user" ? "taken" : linking ? "linking" : "sign-in";

let taken: Return | undefined;

/**
 * Reads why the page was opened, and takes it out of the address at once: a token must not stay in the history, or go
 * along when the address is copied. It counts only in the tab that began the sign-in. Anyone can send a reader a link
 * with the token of their own account, and the reader's notes would then go into it.
 */
export function takeReturn(): Return | undefined {
  if (!server) return undefined;
  try {
    const address = new URL(location.href);
    const query = address.searchParams;
    const why = query.get("account");
    const token = query.get("ott");
    if (why !== null || token !== null) {
      const error = query.get("error");
      for (const name of ["account", "ott", "error", "error_description"]) query.delete(name);
      history.replaceState(null, "", address.pathname + address.search + address.hash);
      const mine = began();
      if (why === "open") taken = { by: "open" };
      else if (mine && token) taken = { by: "in", token };
      else if (mine && why === "linked") taken = { by: "linked" };
      else if (mine) taken = { by: "failed", what: refused(mine.linking, error) };
    } else if (sessionStorage.getItem(reopenKey)) {
      sessionStorage.removeItem(reopenKey);
      taken = { by: "open" };
    }
  } catch {
    // Storage disabled: there is no account to keep either.
  }
  return taken;
}

/** The return was acted on: opening the reader again in this tab is an ordinary visit. */
export function forgetReturn() {
  taken = undefined;
}
