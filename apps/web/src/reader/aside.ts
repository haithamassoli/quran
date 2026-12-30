/** What this browser and the reader's account last agreed on for a space of the sync (src/account/spaces.ts). */
export const stateKey = (space: "library" | "passages" | "record") => `aywabayan.sync.${space}`;
/** By what a later visit knows that a space has not changed since (src/account/agreed.ts). It goes with the state. */
export const agreedKey = (space: Parameters<typeof stateKey>[0]) => `${stateKey(space)}.agreed`;

/**
 * Copies what [key] stores aside, before anything is written in its place: a later version may read what this one
 * cannot. The account is then met anew, now or at the next sign-in: compared with what both had, all that the new text
 * lacks would pass for deleted, and go from every device.
 */
export function setAside(key: string, space: "library" | "record") {
  const text = localStorage.getItem(key);
  if (text === null) return;
  const place = `${key}.unreadable`;
  const taken = localStorage.getItem(place);
  if (taken !== text) localStorage.setItem(taken === null ? place : `${place}.${Date.now()}`, text);
  const state = localStorage.getItem(stateKey(space));
  if (state === null) return;
  // Whose data it is stays known.
  let account: unknown;
  try {
    account = JSON.parse(state)?.account;
  } catch {
    // Nobody's, then.
  }
  localStorage.setItem(stateKey(space), JSON.stringify({ account }));
}
