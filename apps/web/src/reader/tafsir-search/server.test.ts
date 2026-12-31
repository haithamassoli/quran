import { execFileSync } from "node:child_process";
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { DatabaseSync } from "node:sqlite";
import { afterAll, beforeAll, beforeEach, expect, it } from "vitest";
import { Pack } from "../pack";

// A pack of three ayahs, indexed by the script that a deployment runs.
const root = mkdtempSync(join(tmpdir(), "tafsir-search-"));
const file = (name: string) => join(root, "tafsir-search", name);
const names = file("topic-names.index");
const topics = file("topics.tsv");
let kept: Buffer;
let subjects: string;

beforeAll(() => {
  const core = new DatabaseSync(join(root, "quran-core.db"));
  core.exec(`CREATE TABLE ayah (ayah_key, surah, ayah, page, text_uthmani, text_plain, section);
    INSERT INTO ayah VALUES (2045, 2, 45, 7, 'نص', 'نص', 0), (2153, 2, 153, 23, 'نص', 'نص', 0), (103003, 103, 3, 601, 'نص', 'نص', 0)`);
  core.close();
  const study = new DatabaseSync(join(root, "quran-study.db"));
  study.exec(`CREATE TABLE tafsir_book (book); INSERT INTO tafsir_book VALUES (1);
    CREATE TABLE tafsir (book, ayah_key, text);
    INSERT INTO tafsir VALUES (1, 2045, 'استعينوا بالصبر على ما نزل بكم.'), (1, 103003, 'أوصى بعضهم بعضا بالصبر.')`);
  study.close();
  execFileSync(process.execPath, ["scripts/build-tafsir-index.mjs"], {
    env: { ...process.env, QURAN_PACK_DIR: root },
    timeout: 25_000,
  });
  kept = readFileSync(names);
  subjects = readFileSync(topics, "utf8");
});
beforeEach(() => {
  writeFileSync(names, kept);
  writeFileSync(topics, subjects);
});
afterAll(() => rmSync(root, { recursive: true }));

// Each a server that starts.
async function search(text: string) {
  const answer = await new Pack(root).searchTafsirs({ text, surah: 0, widened: true, offset: 0 });
  if ("unavailable" in answer) throw new Error("The search is off");
  return answer;
}

it("answers the same without the names of the subjects, or with damaged ones", async () => {
  const whole = await search("الصبر");
  expect(whole.topics.length).toBeGreaterThan(1);
  expect(whole.hits.length).toBeGreaterThan(1);
  const middle = Buffer.from(kept);
  middle.fill(0, 60_000, 60_100);
  for (const bytes of [Buffer.alloc(0), kept.subarray(0, 90_000), middle]) {
    writeFileSync(names, bytes);
    expect(await search("الصبر")).toEqual(whole);
  }
  rmSync(names);
  expect(await search("الصبر")).toEqual(whole);
});

it("finds new subjects by their names beside the names of the old ones", async () => {
  const [topic] = (await search("الصبر")).topics;
  writeFileSync(topics, subjects.replace(`\t${topic?.name}\t`, "\tالكهرباء\t"));
  expect((await search("الكهرباء")).topics[0]).toEqual({ ...topic, name: "الكهرباء" });
});

it("gets ready once, and lets a search that waits go before the tafsirs", async () => {
  const pack = new Pack(root);
  const order: string[] = [];
  setImmediate(() => order.push("search"));
  await pack.prepareSearches().then(() => order.push("ready"));
  expect(order).toEqual(["search", "ready"]);
  const again = performance.now();
  await pack.prepareSearches();
  expect(performance.now() - again).toBeLessThan(5);
});
