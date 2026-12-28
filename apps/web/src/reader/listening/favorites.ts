import { useSyncExternalStore } from "react";
import { recall, remember } from "../settings";

/**
 * The starred reciters and selected recitations (native `ListeningFavorites`), by their ids: one that this version does
 * not know stays saved, though it has no row.
 */
export interface Favorites {
  reciters: readonly string[];
  excerpts: readonly string[];
}
type Kind = keyof Favorites;

export const favoriteKeys: Record<Kind, string> = {
  reciters: "listening-favorite-reciters",
  excerpts: "listening-favorite-excerpts",
};

/** The form of an id in a backup (core `BackupIds.isReciter`): one of another form would have the whole file refused. */
const isId = (id: unknown): id is string =>
  typeof id === "string" && id.length <= 200 && /^[A-Za-z0-9][A-Za-z0-9_.-]*$/.test(id);

/** The ids kept as [text], or none when it is not a list of them. */
export function readFavorites(text: string | null): string[] {
  try {
    const ids: unknown = JSON.parse(text ?? "[]");
    return Array.isArray(ids) ? [...new Set(ids.filter(isId))] : [];
  } catch {
    return [];
  }
}

const none: Favorites = { reciters: [], excerpts: [] };
let stars = none;
/** What was saved when [stars] was last brought up to it. */
const seen: Record<Kind, string | null> = { reciters: null, excerpts: null };

/**
 * The stars, with what another tab saved since. A list that is saved as it was stays as it is here: where the browser
 * cannot write, the stars of this visit are nowhere else.
 */
export function currentFavorites(): Favorites {
  for (const kind of ["reciters", "excerpts"] as const) {
    const text = recall(favoriteKeys[kind]);
    if (text === seen[kind]) continue;
    seen[kind] = text;
    stars = { ...stars, [kind]: readFavorites(text) };
  }
  return stars;
}

const listeners = new Set<() => void>();
function subscribe(listener: () => void) {
  listeners.add(listener);
  window.addEventListener("storage", listener);
  return () => {
    listeners.delete(listener);
    window.removeEventListener("storage", listener);
  };
}

export const useFavorites = () => useSyncExternalStore(subscribe, currentFavorites, () => none);

export const isStarred = (stars: Favorites, kind: Kind, id: string) => stars[kind].includes(id);

/** What is starred in either. */
export const withStars = (a: Favorites, b: Favorites): Favorites => ({
  reciters: [...new Set([...a.reciters, ...b.reciters])],
  excerpts: [...new Set([...a.excerpts, ...b.excerpts])],
});

export function toggleStar(kind: Kind, id: string) {
  // As the reader saw it, whatever another tab has done to it since.
  const starred = isStarred(stars, kind, id);
  const others = currentFavorites()[kind].filter((other) => other !== id);
  const next = starred ? others : [...others, id];
  remember(favoriteKeys[kind], JSON.stringify(next));
  seen[kind] = recall(favoriteKeys[kind]);
  stars = { ...stars, [kind]: next };
  for (const listener of listeners) listener();
}
