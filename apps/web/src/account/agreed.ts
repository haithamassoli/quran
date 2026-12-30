/**
 * Most syncs find nothing to do, on either side. To find that out, a space reads every row, encodes it and compares it
 * with the state, on the main thread and twice. The outcome depends on nothing but the texts it reads and the code that
 * reads them, so while both are what they were when nothing was left to do, there still is nothing.
 *
 * In this tab the texts themselves are kept, and compared to the letter. For the next visit there is their SHA-256 with
 * the name of the build, for another build may read them otherwise. A wrong «the same» would leave what the reader wrote
 * unsent, so every doubt means «not the same», and the space is then read in full: that only takes longer.
 */
import { agreedKey, type stateKey } from "@/reader/aside";

type Get = (key: string) => string | null;
type Texts = Map<string, string | null>;

/** Reads through [get] and keeps what was read: what a space depends on is what it asked for, so no list can lack it. */
export function traced(get: Get) {
  const texts: Texts = new Map();
  function read(key: string) {
    const text = get(key);
    texts.set(key, text);
    return text;
  }
  return { texts, get: read };
}

/** As kept for the next visit. The texts are named by their keys, and [digest] is of all of it ([digestOf]). */
interface Note {
  keys: string[];
  request: string;
  digest: string;
}

/** What one space was when it and the account of [user] had the same, and nothing here waited to be sent. */
export interface Agreed {
  user: string;
  /** What the server is asked with from there: no push, only how far the space has come. */
  request: string;
  texts: Texts;
}

export function agreement(space: Parameters<typeof stateKey>[0]) {
  const noteKey = agreedKey(space);
  let agreed: Agreed | undefined;
  let noted = true;
  let recalled = false;

  /** What to ask the server with, if everything [get] gives is as it was agreed on; the work is to be done otherwise. */
  function request(user: string, get: Get) {
    if (agreed?.user !== user) return undefined;
    for (const [key, text] of agreed.texts) if (get(key) !== text) return undefined;
    return agreed.request;
  }

  return {
    request,
    /**
     * Takes up what an earlier visit noted, once in a tab. [read] is only asked when there is a note. It says nothing of
     * the texts a moment later: [request] compares them in the step itself.
     */
    async recall(user: string, read: () => Get | Promise<Get>) {
      if (recalled) return;
      recalled = true;
      try {
        const note: Note | null = JSON.parse(localStorage.getItem(noteKey) ?? "null");
        if (!note) return;
        const get = await read();
        const texts: Texts = new Map(note.keys.map((key) => [key, get(key)]));
        const found = { user, request: note.request, texts };
        const digest = await digestOf(found);
        if (digest !== undefined && digest === note.digest) agreed = found;
      } catch {
        // No note this version can read, or a browser without what it takes.
      }
    },
    /** From here on nothing is to be done while [found] stands. */
    agree(found: Agreed) {
      agreed = found;
      noted = false;
    },
    /**
     * Notes for the next visit what this tab agreed on. [mayStill] is asked once the digest is made: the reader may have
     * left or erased it all meanwhile, and nothing of it may stay behind.
     */
    async note(mayStill: () => boolean) {
      if (!agreed || noted) return;
      noted = true;
      const { texts, request } = agreed;
      try {
        const digest = await digestOf(agreed);
        if (digest === undefined || !mayStill()) return;
        const note: Note = { keys: [...texts.keys()], request, digest };
        localStorage.setItem(noteKey, JSON.stringify(note));
      } catch {
        // No room for it: the next visit reads the space in full.
      }
    },
  };
}

/** `undefined` where the build has no name (development) or the browser no Web Crypto (a page without HTTPS). */
async function digestOf({ user, request, texts }: Agreed) {
  const build = process.env.WEB_BUILD;
  if (!build || !globalThis.crypto?.subtle) return undefined;
  // As JSON no two lists of texts read alike, not even with half a surrogate pair, which UTF-8 has no bytes for.
  const all = JSON.stringify([build, user, request, ...texts]);
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(all));
  return btoa(String.fromCharCode(...new Uint8Array(digest)));
}

/** Whether the [answer] to a [request] that sent nothing has nothing either: no row, no refusal, nothing further on. */
export function saysNothing(request: string, answer: string) {
  const asked = JSON.parse(request);
  const { space, cursor, epoch, accepted, rows, more, restart, limit, ...others } =
    JSON.parse(answer);
  return (
    !asked.push &&
    space === asked.space &&
    cursor === asked.cursor &&
    (epoch ?? null) === (asked.epoch ?? null) &&
    Array.isArray(rows) &&
    rows.length === 0 &&
    Object.keys(accepted ?? {}).length === 0 &&
    !more &&
    !restart &&
    !limit &&
    Object.keys(others).length === 0
  );
}
