import { expect, it, vi } from "vitest";
import { dayNumber } from "../days";
import { fakeBrowser } from "../fake-browser";
import type { Ayah, Word } from "../types";
import type { Answer, Command, Grade, HifzRecord } from "./model";
import { hifzKey } from "./present";

const stored = fakeBrowser();
/** The store of a tab of its own. */
async function tab() {
  vi.resetModules();
  return import("./store");
}
const know = (...units: number[]) => ({
  type: "know" as const,
  known: units.map((unit) => ({ unit, strength: "strong" as const })),
});
/** The last page recited whole, as memorization keeps it. */
const recite604 = () =>
  stored.set(
    "aywabayan.practice",
    JSON.stringify({
      color: "orange",
      byWord: false,
      seconds: 1,
      marks: {},
      pages: { 604: { at: Date.UTC(2026, 11, 1, 12), words: 60, mistakes: 0, hints: 0 } },
    }),
  );
const ids = ({ units }: HifzRecord) => units.map(({ id }) => id);

it("adds to what another tab wrote meanwhile", async () => {
  const [first, second] = [await tab(), await tab()];
  first.sendHifz(know(3));
  second.sendHifz(know(5));
  first.sendHifz(know(7));
  expect(ids(first.hifzRecord())).toEqual([3, 5, 7]);
  expect(ids(second.hifzRecord())).toEqual([3, 5, 7]);
});

it("copies a record it cannot read aside, before the first change takes its place", async () => {
  const { hifzRecord, sendHifz } = await tab();
  const unreadableKey = `${hifzKey}.unreadable`;
  stored.set(hifzKey, '{"units": broken');
  expect(hifzRecord().units).toEqual([]);
  expect(stored.has(unreadableKey)).toBe(false);
  sendHifz(know(1));
  sendHifz(know(2));
  expect(stored.get(unreadableKey)).toBe('{"units": broken');
  expect(ids(hifzRecord())).toEqual([1, 2]);
});

it("works a record out once for all the screens, and again when it or the day is another", async () => {
  const [{ hifzBook, sendHifz, shownOf }, other] = [await tab(), await tab()];
  const today = dayNumber();
  sendHifz(know(1));
  const shown = shownOf(hifzBook(), today);
  expect(shownOf(hifzBook(), today)).toBe(shown);
  expect(shownOf(hifzBook(), today + 1)).not.toBe(shown);
  other.sendHifz(know(2));
  expect(ids(shownOf(hifzBook(), today).record)).toEqual([1, 2]);
  sendHifz(know(3));
  expect(ids(shownOf(hifzBook(), today).record)).toEqual([1, 2, 3]);
  // What there was no room to store is shown all the same: the text in the browser is the same as before.
  localStorage.setItem = () => {
    throw new Error("QuotaExceededError");
  };
  expect(sendHifz(know(4))).toBe(false);
  expect(ids(shownOf(hifzBook(), today).record)).toEqual([1, 2, 3, 4]);
});

it("starts from the pages recited before there was a record, and keeps them with the first change", async () => {
  recite604();
  const { hifzRecord, sendHifz } = await tab();
  // The last page holds three surahs.
  expect(hifzRecord().units.map(({ results }) => results[0]?.grade)).toEqual(
    Array(3).fill("strong"),
  );
  sendHifz(know(0));
  expect(hifzRecord().units).toHaveLength(4);
});

it("keeps what it could not store when a page is recited after it", async () => {
  const { hifzRecord, sendHifz } = await tab();
  localStorage.setItem = () => {
    throw new Error("QuotaExceededError");
  };
  expect(sendHifz(know(4))).toBe(false);
  recite604();
  expect(ids(hifzRecord())).toEqual([4]);
});

it("counts from a take only the units recited whole, by the lines that went wrong", async () => {
  const { allUnits } = await tab();
  const { recitationOf, takenUnits } = await import("./take");
  const units = allUnits().filter(({ page }) => page === 604);
  // Four words to an ayah and a line to each ayah.
  const words = units.flatMap(({ surah, firstAyah, lastAyah }, i) =>
    Array.from({ length: (lastAyah - firstAyah + 1) * 4 }, (_, n) => {
      const ayah = firstAyah + Math.floor(n / 4);
      const word = (n % 4) + 1;
      return { key: surah * 1e6 + ayah * 1000 + word, surah, ayah, word, line: i * 8 + ayah };
    }),
  ) as Word[];
  const [ikhlas, falaq, nas] = units.map(({ id }) => id) as [number, number, number];
  const reached = new Set(words.filter((w) => w.surah < 114 || w.ayah < 3).map((w) => w.key));
  const lesson = { unit: nas, from: 1, to: 2, part: "new" as const, done: false };
  const record = {
    units: [{ id: ikhlas, from: 1, to: 4 }],
    day: { items: [lesson] },
  } as unknown as HifzRecord;
  const taken = takenUnits(words, units, reached, record);
  expect(taken.map(({ unit, from, to, unknown }) => [unit, from, to, unknown])).toEqual([
    [ikhlas, 1, 4, false],
    // Not memorized, and nothing the plan asked for.
    [falaq, 1, 5, true],
    [nas, 1, 2, false],
  ]);
  const wrong = new Set([112001001, 112001002, 112003001]);
  const [first] = taken;
  if (!first) throw new Error("Nothing was taken");
  expect(recitationOf(first, wrong, 9)).toMatchObject({ at: 9, faults: 2, ayahs: [1, 3] });
  expect(recitationOf(first, new Set(), 9)).toMatchObject({ grade: "strong", faults: 0 });
  expect(recitationOf(first, wrong, 9, "strong").grade).toBe("strong");
});

it("leaves a unit alone when what is known is saved with nothing changed about it", async () => {
  const { hifzRecord, sendHifz } = await tab();
  const { changes, draftOf } = await import("./known");
  sendHifz(know(1, 2), { type: "place", units: [1], grade: "strong" });
  const draft = () => draftOf(hifzRecord());
  expect(changes(draft(), draft())).toEqual({ gone: [], known: [] });
  const fair = { unit: 2, strength: "fair" as const };
  expect(changes(draft(), new Map([...draft(), [2, fair]]))).toEqual({ gone: [], known: [fair] });
});

it("puts what a test missed in the weak spots once, and leaves the record alone when it is mastered", async () => {
  const { hifzRecord, keepTest, scoreTest, sendHifz } = await tab();
  const { practicePreferences, track } = await import("../practice/settings");
  const { dueAyahs } = await import("../practice/progress");
  const due = () => [...dueAyahs(practicePreferences())];
  sendHifz(know(0));
  track("master", 1002000);
  const request = { firstPage: 1, lastPage: 1, kinds: ["complete" as const], count: 2 };
  const question = { kind: "complete" as const, options: [] };
  const test = scoreTest("quick", request, [
    {
      question: { ...question, ayah: 0, first: 0, last: 0 },
      grade: "strong",
      prompts: 0,
      openings: 0,
    },
    {
      question: { ...question, ayah: 1, first: 1, last: 1 },
      grade: "lost",
      prompts: 0,
      openings: 0,
    },
  ]);
  expect(keepTest(test)).toBe(true);
  const once = { due: due(), items: practicePreferences().items, record: hifzRecord() };
  expect(once.due).toEqual([1002]);
  keepTest(test);
  expect({ due: due(), items: practicePreferences().items, record: hifzRecord() }).toEqual(once);
  track("master", 1002000);
  expect(due()).toEqual([]);
  expect(hifzRecord()).toEqual(once.record);
});

/** Starts the record of a reader who memorized a page or more, whole. */
async function pagesKnown(...pages: number[]): Promise<Command> {
  const { hifzRecord, unitsOfPages } = await import("./store");
  const known = pages.flatMap((page) =>
    unitsOfPages(page).map(({ id }) => ({ unit: id, strength: "strong" as const })),
  );
  return { type: "begin", plan: hifzRecord().plan, known };
}

it("keeps the similar ayahs a take mixed until every note of them is dismissed", async () => {
  const { hifzRecord, memorizedBook, sendHifz } = await tab();
  const { takePairs } = await import("./pairs");
  const { tableOf } = await import("../similar/table");
  const { SimilarBook } = await import("@/lib/quran");
  const book = new SimilarBook("1\t2:58:1-5/2.3,7:161:1-6/2.3.4\n");
  const rows = [2058, 7161].map((key) => ({ key, text: "a b c d e f" }));
  const slips = tableOf(book, rows as Ayah[])
    .slips({ stretches: [], withdrawn: [] }, [2058002])
    .map(({ info }) => info);
  // Before there is a record a take says nothing of it, and starts none.
  expect(memorizedBook()).toBeUndefined();
  expect(takePairs(1)(slips)).toEqual({ mixed: false, saved: true });
  expect(stored.has("aywabayan.hifz")).toBe(false);

  // The page of al-Baqarah 58.
  sendHifz(await pagesKnown(9));
  const keep = takePairs(2);
  const before = stored.get("aywabayan.hifz");
  keep([]);
  expect(stored.get("aywabayan.hifz")).toBe(before);
  expect(keep(slips).mixed).toBe(true);
  expect(hifzRecord().pairs).toMatchObject([{ id: "2:58|7:161", step: 0 }]);
  expect(keep([]).mixed).toBe(false);
  expect(hifzRecord().pairs).toEqual([]);
});

it("keeps what a test says of similar ayahs, and asks again about a comparison the reader saved", async () => {
  const { hifzRecord, keepTest, memorizedBook, scoreTest, sendHifz } = await tab();
  const { pairsRequest, testPairs } = await import("./pairs");
  const saved = { color: "orange", byWord: false, seconds: 1, marks: {} };
  stored.set("aywabayan.practice", JSON.stringify({ ...saved, comparisons: { "2058|7161": "" } }));
  sendHifz(await pagesKnown(9));
  // As the web keeps them, the ayahs have no colon.
  expect(memorizedBook()?.duePairs(dayNumber(), ["2:58|7:161"])).toEqual(["2:58|7:161"]);
  // Al-Baqarah 58 asked beside al-A'raf 161, and al-Baqarah 60 beside al-A'raf 160.
  const answer = (first: number, ayah: number, grade: Grade): Answer => ({
    question: { kind: "similar", ayah, first, last: first, options: [] },
    grade,
  });
  const answers = [answer(64, 1114, "strong"), answer(66, 1113, "weak")];
  const test = scoreTest("practice", pairsRequest(["2:58|7:161", "2:60|7:160"]), answers);
  keepTest(test, ...testPairs(test.at, answers));
  expect(hifzRecord().tests).toHaveLength(1);
  expect(hifzRecord().pairs).toMatchObject([
    // Told apart once, a saved one is not settled yet.
    { id: "2:58|7:161", step: 1, at: test.at },
    { id: "2:60|7:160", step: 0, at: test.at },
  ]);
});
