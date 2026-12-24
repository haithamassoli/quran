import { surahCount, TafsirIndexWriter, TafsirTextSearch } from "@/lib/quran";
import { alone, installedBooks, readChapter } from "../study/tafsir-db";
import { answerFrom, type EntryRef, entryId } from "./answer";
import type { Reply, Request } from "./client";
import type { TafsirQuery } from "./query";
import {
  removeStrayIndexes,
  saveDictionary,
  savedDictionary,
  savedIndex,
  saveIndex,
} from "./storage";

/*
 * The search in the tafsirs the reader downloaded, off the page's thread: an index per book, built from its chapters
 * one at a time and kept in IndexedDB. The subjects of the Quran stay with the server, which has them for every query.
 */

/** The books in [engine]. */
const added = new Set<number>();
let loading: Promise<TafsirTextSearch> | undefined;

function engine() {
  loading ??= readDictionary().then((dictionary) => new TafsirTextSearch(dictionary, "", null));
  return loading;
}

/** The dictionary kept from an earlier search, renewed for the next one; the server's own the first time. */
async function readDictionary() {
  const saved = await savedDictionary().catch(() => undefined);
  const fresh = fetch("/api/mushaf/tafsir-search/dictionary", {
    signal: AbortSignal.timeout(10_000),
  })
    .then(async (response) => {
      if (!response.ok) return "";
      const text = await response.text();
      if (text !== saved) await saveDictionary(text).catch(() => {});
      return text;
    })
    // Without it the reader's own words are searched.
    .catch(() => "");
  return saved ?? fresh;
}

async function addSaved(search: TafsirTextSearch, book: number) {
  if (added.has(book)) return true;
  const bytes = await savedIndex(book).catch(() => undefined);
  if (!bytes) return false;
  search.addSource(String(book), bytes);
  added.add(book);
  return true;
}

/** Answers from the books whose index is ready, and names the others. */
async function search(query: TafsirQuery, books: number[]) {
  const search = await engine();
  const ready: number[] = [];
  for (const book of books) if (await addSaved(search, book)) ready.push(book);
  const pending = books.filter((book) => !ready.includes(book));
  return { answer: await answerFrom(search, query, ready, readEntries), pending };
}

/** The texts of [entries], one chapter in memory at a time. */
async function readEntries(entries: EntryRef[]) {
  const texts = new Map<string, string>();
  const wanted = new Map<string, EntryRef[]>();
  for (const entry of entries) {
    const chapter = `${entry.book}:${Math.floor(entry.key / 1000)}`;
    wanted.set(chapter, [...(wanted.get(chapter) ?? []), entry]);
  }
  for (const [chapter, refs] of wanted) {
    const [book = 0, surah = 0] = chapter.split(":").map(Number);
    const { passages, verses } = await readChapter(book, surah);
    for (const ref of refs) texts.set(entryId(ref), passages[verses[ref.key % 1000] ?? 0] ?? "");
  }
  return texts;
}

const building = new Map<number, Promise<void>>();

async function build(books: number[]) {
  await installedBooks()
    .then(removeStrayIndexes)
    .catch(() => {});
  for (const book of books) {
    const running = building.get(book) ?? buildOne(book).finally(() => building.delete(book));
    building.set(book, running);
    await running;
  }
  // The dictionary is kept with the first index, for a first search that may come without a connection.
  if (!(await savedDictionary().catch(() => ""))) await engine();
}

async function buildOne(book: number) {
  if (await savedIndex(book)) return;
  const writer = new TafsirIndexWriter();
  for (let surah = 1; surah <= surahCount; surah++) {
    const { passages, verses } = await readChapter(book, surah);
    // In the order of the ayahs: an object lists its number keys in ascending order.
    for (const [ayah, passage] of Object.entries(verses))
      writer.add(surah, Number(ayah), passages[passage] ?? "");
  }
  const bytes = writer.build();
  // The book may have been deleted meanwhile; while its lock is held, it cannot be.
  await alone(book, async () => {
    if (!(await installedBooks()).includes(book)) return;
    // Without room for it, this visit still has the index.
    await saveIndex(book, bytes).catch(() => {});
    if (!loading) return;
    (await loading).addSource(String(book), bytes);
    added.add(book);
  });
}

async function forget(book: number) {
  if (!added.delete(book)) return;
  (await engine()).removeSource(String(book));
}

function handle(request: Request) {
  switch (request.type) {
    case "search":
      return search(request.query, request.books);
    case "prepare":
      return build(request.books);
    case "forget":
      return forget(request.book);
    case "files":
      return [location.href, ...performance.getEntriesByType("resource").map(({ name }) => name)];
  }
}

addEventListener("message", async ({ data }: MessageEvent<{ id: number; request: Request }>) => {
  let reply: Reply;
  try {
    reply = { id: data.id, value: await handle(data.request) };
  } catch (error) {
    reply = { id: data.id, error: String(error) };
  }
  postMessage(reply);
});
