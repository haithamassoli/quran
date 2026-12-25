import { createStore } from "@/reader/store";
import type { Refused } from "./present";
import { currentAccount, type Trouble } from "./session";

export interface Status {
  /** A sign-in came back and its session is being opened. */
  entering: boolean;
  /** A provider's page came back to be added to the account. */
  joining: boolean;
  syncing: boolean;
  /** Why the last run did not finish; `undefined` when it did, or none has run yet. */
  trouble?: Trouble | "storage";
  /** The first run of this account in this browser ended while the page was open. */
  merged: boolean;
  /** A sign-in or a link that came back without an account; until the next one begins. */
  refused?: Refused;
}

export const status = createStore<Status>({
  entering: false,
  joining: false,
  syncing: false,
  merged: false,
});
export const setStatus = (changes: Partial<Status>) =>
  status.update({ ...status.snapshot(), ...changes });

/** When this browser and the account of `account` last had the same data. */
export const syncedKey = "aywabayan.sync.at";

/** In milliseconds; `undefined` before the first run of this account here has ended. */
export function lastSync(): number | undefined {
  try {
    const { account, at } = JSON.parse(localStorage.getItem(syncedKey) ?? "{}");
    return account && account === currentAccount()?.user.id ? at : undefined;
  } catch {
    return undefined;
  }
}
export function noteSync(user: string) {
  localStorage.setItem(syncedKey, JSON.stringify({ account: user, at: Date.now() }));
}
