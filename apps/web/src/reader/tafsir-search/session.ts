import { readData } from "../data";
import { prepareBooks, searchDownloaded } from "./client";
import { mergeHits } from "./merge";
import {
  type Expansion,
  packBooks,
  pageSize,
  type TafsirAnswer,
  type TafsirHit,
  type TafsirQuery,
  type Topic,
  toParams,
  type Unavailable,
} from "./query";

/** What the search knows so far. */
export interface Found {
  status: "loading" | "ready";
  /** The subjects of the Quran that match; undefined when this search could not ask for them. */
  topics?: Topic[];
  hits: TafsirHit[];
  total: number;
  /** Whether there is more to show, is being read, or could not be. */
  more: "none" | "ready" | "loading" | "failed";
  expansions: Expansion[];
  suggestion: string | null;
  /** What became of the six books and the subjects; `skipped` when the reader chose other books. */
  server: "ok" | "skipped" | "unavailable" | "offline" | "failed";
  /** Whether any downloaded book was to be searched, how many are being prepared, and whether that failed. */
  downloaded: { asked: boolean; preparing: number; failed: boolean };
}

export const nothingYet: Found = {
  status: "loading",
  hits: [],
  total: 0,
  more: "none",
  expansions: [],
  suggestion: null,
  server: "ok",
  downloaded: { asked: false, preparing: 0, failed: false },
};

/** One place that answers: its first answer, and all the hits read from it. */
interface Side {
  first?: TafsirAnswer;
  hits: TafsirHit[];
  read: (offset: number) => Promise<TafsirAnswer>;
}

/** How long the answer of one place waits for the other's, so that the list does not move once it shows. */
const patience = 1500;

/**
 * Searches the six books on the server and the downloaded [installed] ones in this browser, and tells [show] what is
 * known, each time more is. [query.books] narrows both. Returns the way to read more hits.
 */
export function searchTafsirs(
  query: Omit<TafsirQuery, "offset">,
  installed: number[],
  show: (found: Found) => void,
  signal: AbortSignal,
) {
  const { books } = query;
  const remote = books?.filter((book) => packBooks.includes(book));
  const local = installed.filter((book) => !books || books.includes(book));
  let state = nothingYet.server;
  let more: Found["more"] = "none";
  let preparing = 0;
  let localFailed = false;
  let wanted = pageSize;

  const server: Side = {
    hits: [],
    read: async (offset) => {
      const params = toParams({ ...query, books: remote, offset });
      const answer = await readData<TafsirAnswer | Unavailable>(`tafsir-search?${params}`, signal);
      if (!("unavailable" in answer)) return answer;
      state = "unavailable";
      throw new Error("Unavailable");
    },
  };
  // The books behind the first page: the next ones continue its list, whatever became ready since.
  let searched = local;
  const device: Side = {
    hits: [],
    read: async (offset) => {
      const found = await searchDownloaded({ ...query, offset }, offset ? searched : local);
      if (!offset) {
        searched = found.searched;
        preparing = found.pending.length;
      }
      return found.answer;
    },
  };
  const sides = [server, device];

  function merged() {
    return mergeHits(sides.map(({ first, hits }) => ({ ranking: first?.ranking ?? [], hits })));
  }
  function publish(status: Found["status"] = "ready") {
    if (signal.aborted) return;
    const { rows, total } = merged();
    const from = server.first ?? device.first;
    show({
      status,
      // The subjects are asked of the whole Quran only.
      topics: query.surah ? undefined : server.first?.topics,
      hits: rows.slice(0, wanted),
      total,
      more,
      expansions: from?.expansions ?? [],
      suggestion: from?.suggestion ?? null,
      server: state,
      downloaded: { asked: local.length > 0, preparing, failed: localFailed },
    });
  }
  /** What reads into the sides, one after the other: two at once would read the same hits and miss the next. */
  let reading = Promise.resolve();
  function inTurn(read: () => Promise<void>) {
    const turn = reading.then(read);
    reading = turn.catch(() => {});
    return turn;
  }
  async function begin(side: Side) {
    const first = await side.read(0);
    side.first = first;
    side.hits = first.hits;
  }
  /** Reads on until as many hits as [wanted] can be shown. */
  const fill = () => inTurn(readOn);
  async function readOn() {
    try {
      for (;;) {
        const { rows, total, next } = merged();
        const side = next === undefined ? undefined : sides[next];
        if (rows.length >= Math.min(wanted, total) || !side) {
          more = total > wanted ? "ready" : "none";
          return;
        }
        const { hits } = await side.read(side.hits.length);
        if (signal.aborted) return;
        if (!hits.length) throw new Error("No more hits");
        side.hits = [...side.hits, ...hits];
      }
    } catch {
      more = "failed";
    }
  }

  async function run() {
    const asked = [
      remote && !remote.length
        ? Promise.resolve().then(() => {
            state = "skipped";
          })
        : begin(server).catch((error) => {
            // fetch throws a TypeError when it cannot reach the server; a browser with a dead connection still
            // calls itself online.
            const unreachable = !navigator.onLine || error instanceof TypeError;
            if (state !== "unavailable") state = unreachable ? "offline" : "failed";
          }),
      local.length
        ? begin(device).catch(() => {
            localFailed = true;
          })
        : Promise.resolve(),
    ];
    const all = Promise.all(asked);
    const late = await Promise.race([
      all.then(() => false),
      new Promise<boolean>((resolve) => setTimeout(resolve, patience, true)),
    ]);
    if (late && sides.some(({ first }) => first)) {
      await fill();
      publish("loading");
    }
    await all;
    await fill();
    publish();
    if (!preparing || signal.aborted) return;
    // One that could not be prepared does not keep the others from being searched.
    await prepareBooks(local).catch(() => {});
    if (signal.aborted) return;
    await inTurn(() => begin(device)).catch(() => {
      localFailed = true;
    });
    if (preparing) localFailed = true;
    preparing = 0;
    await fill();
    publish();
  }
  void run();

  return async function readMore() {
    if (more === "loading") return;
    if (more !== "failed") wanted += pageSize;
    more = "loading";
    publish();
    await fill();
    publish();
  };
}
