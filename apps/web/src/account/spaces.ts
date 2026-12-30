/**
 * The stores of the reader as the three spaces of the sync (docs/internals/sync.md). Each step is one transaction: it
 * reads the data and the state, and writes both or neither. The data keeps its own stores and shapes, and crosses to
 * the sync's through the backup's converters (reader/backup/convert.ts).
 *
 * `library` and `record` are in localStorage, where a step is one synchronous block that no other code of this tab can
 * come between; of two tabs only one syncs at a time (sync.ts). `passages` is in the annotations' IndexedDB, in a
 * transaction of its own.
 *
 * What a store cannot read is set aside, and the state of its space is forgotten with it: the browser then meets the
 * account anew and gets back what is there, where it would otherwise report it as deleted.
 */
import {
  bookmarkIds,
  emptyHifz,
  emptyWird,
  type HifzBook,
  heldLibrary,
  heldPassages,
  heldRecord,
  readHifz,
  readSyncBook,
  readWird,
  type SyncBook,
  type SyncHeld,
  type SyncResult,
  type WirdBook,
} from "@/lib/quran";
import { type Annotation, annotationStore, syncAnnotations } from "@/reader/annotations/store";
import { stateKey } from "@/reader/aside";
import {
  annotationIn,
  annotationsOut,
  exercisesOut,
  placeIn,
  savedIn,
  savedOut,
  slotOut,
  withExercises,
} from "@/reader/backup/convert";
import { readable } from "@/reader/backup/readable";
import { currentTab, whileUnchanged } from "@/reader/backup/tabs";
import { writeAll } from "@/reader/backup/write";
import { hifzKey } from "@/reader/hifz/present";
import { type Favorites, favoriteKeys, isVoiceId } from "@/reader/listening/favorites";
import {
  defaultSlots,
  type Saved,
  type Slot,
  savedKey,
  slotsKey,
  validSaved,
  validSlot,
} from "@/reader/navigation/library";
import { pageKey, pageTimeKey } from "@/reader/place";
import { defaults, type Preferences, practiceKey, readPractice } from "@/reader/practice/settings";
import { wirdKey } from "@/reader/wird/present";
import { type Agreed, agreement, saysNothing, traced } from "./agreed";
import { currentAccount } from "./session";

type SpaceName = "library" | "passages" | "record";
export const spaceNames: SpaceName[] = ["library", "passages", "record"];

export interface Space {
  name: SpaceName;
  /**
   * Puts what changed here in the state as its push, unless it only [listens], and stores it. What to ask the server with
   * comes back.
   */
  prepare(user: string, listens?: boolean): Promise<Asked>;
  /** Whether something here is not in the account of [user] yet. Only before the data is erased (actions.ts). */
  waits(user: string): Promise<boolean>;
  /** Writes what the server's [answer] to [asked] changes. */
  apply(user: string, asked: Asked, answer: string): Promise<Applied>;
}
interface Applied {
  /** There are more rows there. */
  more: boolean;
  /** Something here is not there yet. */
  waits: boolean;
  /** Why the server took nothing of what was sent: the same would be refused again. */
  limit?: string;
}
export interface Asked {
  /** The space's part of the request, as JSON. */
  request: string;
  pending: boolean;
}

type Values = Record<string, string | null>;
type Get = (key: string) => string | null;

/** The state as stored: of one account, so that another one that signs in here is met as a new one. */
const stateFor = (user: string, state: SyncBook) =>
  JSON.stringify({ account: user, state: state.stored() });

function stateOf(space: SpaceName, user: string, stored: string | null | undefined) {
  const { account, state } = ownerOf(stored);
  return readSyncBook(space, account === user ? (state ?? null) : null);
}
function ownerOf(stored: string | null | undefined): { account?: string; state?: string } {
  try {
    return JSON.parse(stored ?? "{}") ?? {};
  } catch {
    return {};
  }
}

/** Whose data is here: the account it was last synced with, also after signing out of it. */
export function owner(): string | undefined {
  const [library, record] = [stateKey("library"), stateKey("record")].map(
    (key) => ownerOf(localStorage.getItem(key)).account,
  );
  return library ?? record;
}

/** The step was overtaken: another tab imported a file, or the reader signed out or in as someone else. */
export class Overtaken extends Error {}

/** Whether [user] is still signed in, and no import or erasing has gone past this tab. */
function mayStill(user: string) {
  const account = currentAccount();
  return currentTab() && account?.user.id === user && !!account.token;
}

/** Runs [step] while no import does, and only for the reader who is still signed in. */
function guarded<T>(user: string, step: () => T | Promise<T>): Promise<T> {
  return whileUnchanged(async () => {
    if (!mayStill(user)) throw new Overtaken();
    return step();
  });
}

/** Tells the open screens of this tab about [key] as the browser tells the other tabs: they all listen to that. */
const announce = (key: string) =>
  window.dispatchEvent(Object.assign(new Event("storage"), { key }));

/** What a store holds, and the [fixes] to write with it: ids it lacked, texts set aside. */
interface Reading {
  held: SyncHeld;
  fixes: Values;
  /** Everything could be read. */
  whole: boolean;
}

function localSpace<R extends Reading>(
  name: SpaceName,
  read: (get: Get) => R,
  /** The stores with the [result] in them; only those that change. */
  changed: (now: R, result: SyncResult) => Values,
): Space {
  const key = stateKey(name);
  const get: Get = (key) => localStorage.getItem(key);
  const agreed = agreement(name);
  function commit(values: Values) {
    for (const written of writeAll(values)) if (written !== key) announce(written);
  }
  return {
    name,
    async waits(user) {
      const now = read(get);
      return !now.whole || stateOf(name, user, get(key)).waiting(now.held);
    },
    async prepare(user, listens) {
      await agreed.recall(user, () => get);
      return guarded(user, () => {
        const same = agreed.request(user, get);
        if (same !== undefined) return { request: same, pending: false };
        const now = read(get);
        const before = stateOf(name, user, now.whole ? get(key) : null);
        const next = listens ? before : before.preparing(now.held, crypto.randomUUID());
        commit({ ...now.fixes, [key]: stateFor(user, next) });
        return { request: next.request(), pending: next.pending };
      });
    },
    async apply(user, asked, answer) {
      const applied = await guarded(user, () => {
        if (agreed.request(user, get) === asked.request && saysNothing(asked.request, answer))
          return { more: false, waits: false };
        const now = read(get);
        const state = stateOf(name, user, get(key));
        // Answered for a state that is no longer here, or beside data that is not: ask again with what there is.
        if (!now.whole || state.request() !== asked.request) return { more: true, waits: true };
        const result = state.received(now.held, answer);
        const values: Values = { ...now.fixes, ...changed(now, result) };
        // Read as it will be, before any of it is written: the state goes in with it.
        const after = traced((key) => (key in values ? (values[key] ?? null) : get(key)));
        const { held, fixes, whole } = read(after.get);
        const next = result.settled(held);
        const stored = stateFor(user, next);
        commit({ ...values, [key]: stored });
        const waits = next.waiting(held);
        // Where a fix is not what is stored, the next step has something to write.
        const steady = whole && Object.entries(fixes).every(([key, fix]) => get(key) === fix);
        if (steady && !waits && !result.more && !result.limit)
          agreed.agree({ user, request: next.request(), texts: after.texts.set(key, stored) });
        return { more: result.more, waits, limit: result.limit ?? undefined };
      });
      await agreed.note(() => mayStill(user));
      return applied;
    },
  };
}

/** Where a text that could not be read goes. An older one there is kept too. */
function aside(key: string, text: string, get: Get): Values {
  const place = `${key}.unreadable`;
  const taken = get(place);
  return { [taken === null || taken === text ? place : `${place}.${Date.now()}`]: text };
}

function list<T>(key: string, valid: (row: T) => boolean, initial: T[], get: Get) {
  const text = get(key);
  if (text === null) return { rows: initial, fixes: {}, whole: true };
  const { rows, whole } = readable(text, valid);
  // The readable rows stay: the screens show none of a list with one that is not.
  const fixes: Values = whole ? {} : { ...aside(key, text, get), [key]: JSON.stringify(rows) };
  return { rows, fixes, whole };
}

interface LibraryReading extends Reading {
  slots: Slot[];
  saved: Saved[];
}

/** A changed row, as shared/core's `SyncResult.items` gives it. */
type Item =
  | {
      type: "bookmark";
      id: string;
      bookmark: ReturnType<typeof slotOut> | null;
    }
  | {
      type: "saved";
      ayah: string;
      source: string | null;
      note: boolean;
      saved: ReturnType<typeof savedOut>[number] | null;
    }
  | {
      type: "passage";
      id: string;
      passage: ReturnType<typeof annotationsOut>[number] | null;
    };

const library = localSpace<LibraryReading>(
  "library",
  (get) => {
    const slots = list(slotsKey, validSlot, defaultSlots, get);
    const saved = list(savedKey, validSaved, [], get);
    const ids = bookmarkIds(
      slots.rows.map(({ color }) => color),
      slots.rows.map(({ name }) => name || null),
      slots.rows.map(({ uid }) => uid ?? null),
      () => crypto.randomUUID(),
    );
    const named = slots.rows.map((slot, i) => (slot.uid ? slot : { ...slot, uid: ids[i] }));
    const fixes: Values = { ...slots.fixes, ...saved.fixes };
    if (slots.rows.some(({ uid }) => !uid)) fixes[slotsKey] = JSON.stringify(named);
    return {
      slots: named,
      saved: saved.rows,
      held: heldLibrary(
        JSON.stringify({
          bookmarks: Object.fromEntries(named.map((slot) => [slot.uid, slotOut(slot)])),
          saved: savedOut(saved.rows),
        }),
      ),
      fixes,
      whole: slots.whole && saved.whole,
    };
  },
  (now, result) => {
    const items: Item[] = JSON.parse(result.items());
    let { slots, saved } = now;
    for (const item of items) {
      if (item.type === "bookmark") slots = withBookmark(slots, item.id, item.bookmark);
      if (item.type === "saved") saved = withSaved(saved, item);
    }
    return {
      ...(slots !== now.slots && { [slotsKey]: JSON.stringify(slots) }),
      ...(saved !== now.saved && {
        [savedKey]: JSON.stringify(saved.toSorted((a, b) => b.at - a.at)),
      }),
    };
  },
);

function withBookmark(
  slots: Slot[],
  uid: string,
  bookmark: ReturnType<typeof slotOut> | null,
): Slot[] {
  if (!bookmark) return slots.filter((slot) => slot.uid !== uid);
  const at = slots.findIndex((slot) => slot.uid === uid);
  const slot: Slot = {
    id: slots[at]?.id ?? 1 + Math.max(-1, ...slots.map(({ id }) => id)),
    uid,
    color: bookmark.color,
    name: bookmark.name ?? "",
    // On a book the web cannot show it stands here without a place, and keeps its own in the account.
    placed: (bookmark.placed && placeIn(bookmark.placed)) ?? undefined,
  };
  return at < 0 ? [...slots, slot] : slots.with(at, slot);
}

function withSaved(rows: Saved[], item: Extract<Item, { type: "saved" }>): Saved[] {
  const { ayah, source, note } = item;
  // Where the row is, in the web's numbers; its page and its time do not matter for that.
  const place = placeIn({ ayah, source, page: 1, at: 1 });
  if (!place) return rows;
  const others = rows.filter(
    (row) => row.key !== place.key || row.book !== place.book || (row.note !== undefined) !== note,
  );
  const row = item.saved && savedIn(item.saved);
  return row ? [row, ...others] : others;
}

interface RecordReading extends Reading {
  practice: Preferences;
}

function book<B>(
  key: string,
  read: (text: string) => B | null | undefined,
  empty: () => B,
  get: Get,
) {
  const text = get(key);
  const found = text === null ? undefined : (read(text) ?? undefined);
  const lost = text !== null && !found;
  return {
    book: found ?? empty(),
    fixes: (lost ? { ...aside(key, text, get), [key]: null } : {}) as Values,
    whole: !lost,
  };
}

const record = localSpace<RecordReading>(
  "record",
  (get) => {
    const hifz = book<HifzBook>(hifzKey, readHifz, emptyHifz, get);
    const wird = book<WirdBook>(wirdKey, readWird, emptyWird, get);
    const text = get(practiceKey);
    const { preferences, whole } = text
      ? readPractice(text)
      : { preferences: defaults, whole: true };
    const reciters = list(favoriteKeys.reciters, isVoiceId, [], get);
    const excerpts = list(favoriteKeys.excerpts, isVoiceId, [], get);
    const fixes: Values = {
      ...hifz.fixes,
      ...wird.fixes,
      ...reciters.fixes,
      ...excerpts.fixes,
    };
    if (text && !whole)
      Object.assign(fixes, aside(practiceKey, text, get), {
        [practiceKey]: JSON.stringify(preferences),
      });
    const page = Number(get(pageKey));
    const placed = Number.isInteger(page) && page >= 1 && page <= 604;
    // A place of before the sync: as old as can be, so that any place another device has a time for goes before it.
    const at = Number(get(pageTimeKey)) || 1;
    if (placed) fixes[pageTimeKey] = String(at);
    return {
      practice: preferences,
      held: heldRecord(
        hifz.book,
        wird.book,
        JSON.stringify(exercisesOut(preferences)),
        JSON.stringify({ reciters: reciters.rows, excerpts: excerpts.rows }),
        placed ? page : null,
        at,
      ),
      fixes,
      whole: hifz.whole && wird.whole && whole && reciters.whole && excerpts.whole,
    };
  },
  (now, result) => {
    const { hifz, wird, practice, page, at } = result;
    const favorites: Favorites | null = JSON.parse(result.favorites ?? "null");
    return {
      ...(hifz && { [hifzKey]: hifz.stored() }),
      ...(wird && { [wirdKey]: wird.stored() }),
      ...(practice && {
        [practiceKey]: JSON.stringify(withExercises(now.practice, JSON.parse(practice))),
      }),
      ...(favorites && {
        [favoriteKeys.reciters]: JSON.stringify(favorites.reciters),
        [favoriteKeys.excerpts]: JSON.stringify(favorites.excerpts),
      }),
      // The open page stays where it is: the next visit opens on the other one.
      ...(page && { [pageKey]: String(page), [pageTimeKey]: String(at) }),
    };
  },
);

/** One transaction over the annotations and their state; the browser's own unless a test keeps them in memory. */
type Transact = typeof syncAnnotations;

export function passagesSpace(transact: Transact, wrote: () => void): Space {
  const held = (rows: Annotation[]) => heldPassages(JSON.stringify(annotationsOut(rows)));
  const agreed = agreement("passages");
  /** The rows as one text, made only when the state is the same. */
  const textsOf =
    (rows: Annotation[], state: string | undefined): Get =>
    (key) =>
      key === "state" ? (state ?? null) : JSON.stringify(rows);
  async function stored() {
    let get: Get = () => null;
    await transact((rows, state) => {
      get = textsOf(rows, state);
      return undefined;
    });
    return get;
  }
  return {
    name: "passages",
    async waits(user) {
      let waits = true;
      await transact((rows, stored) => {
        waits = stateOf("passages", user, stored).waiting(held(rows));
        return undefined;
      });
      return waits;
    },
    async prepare(user, listens) {
      await agreed.recall(user, stored);
      return guarded(user, async () => {
        let asked: Asked = { request: "", pending: false };
        await transact((rows, stored) => {
          const same = agreed.request(user, textsOf(rows, stored));
          if (same !== undefined) {
            asked = { request: same, pending: false };
            return undefined;
          }
          const before = stateOf("passages", user, stored);
          const next = listens ? before : before.preparing(held(rows), crypto.randomUUID());
          asked = { request: next.request(), pending: next.pending };
          return { state: stateFor(user, next) };
        });
        return asked;
      });
    },
    async apply(user, asked, answer) {
      const applied = await guarded(user, async () => {
        let applied: Applied = { more: true, waits: true };
        let changed = false;
        let found: Agreed | undefined;
        await transact((rows, stored) => {
          const same = agreed.request(user, textsOf(rows, stored));
          if (same === asked.request && saysNothing(asked.request, answer)) {
            applied = { more: false, waits: false };
            return undefined;
          }
          const state = stateOf("passages", user, stored);
          if (state.request() !== asked.request) return undefined;
          const result = state.received(held(rows), answer);
          const put: Annotation[] = [];
          const remove: string[] = [];
          for (const item of JSON.parse(result.items()) as Item[]) {
            if (item.type !== "passage") continue;
            const row = item.passage && annotationIn(item.passage);
            if (row) put.push(row);
            else if (!item.passage) remove.push(item.id);
          }
          const gone = new Set([...remove, ...put.map(({ id }) => id)]);
          const after = [...rows.filter(({ id }) => !gone.has(id)), ...put];
          const now = held(after);
          const next = result.settled(now);
          const kept = stateFor(user, next);
          applied = {
            more: result.more,
            waits: next.waiting(now),
            limit: result.limit ?? undefined,
          };
          changed = gone.size > 0;
          if (!applied.more && !applied.waits && !applied.limit) {
            // In the order the database gives them, by their ids.
            if (changed) after.sort((a, b) => (a.id < b.id ? -1 : 1));
            const read = traced(textsOf(after, kept));
            read.get("state");
            read.get("rows");
            found = { user, request: next.request(), texts: read.texts };
          }
          return { put, remove, state: kept };
        });
        // Only once the transaction has written it.
        if (found) agreed.agree(found);
        if (changed) wrote();
        return applied;
      });
      await agreed.note(() => mayStill(user));
      return applied;
    },
  };
}

export const spaces: Space[] = [
  library,
  passagesSpace(syncAnnotations, () => annotationStore().refresh()),
  record,
];
