/**
 * Builds what the server searches the tafsirs with (src/reader/tafsir-search/server.ts), from the study database of
 * the data pack: an index per book, two of the subjects, and copies of the dictionary and the subjects, in
 * `tafsir-search/` beside the database. About 17 MB and half a minute. Run it again after a new pack, a change of the
 * dictionary or a new version of the index (`TafsirIndex.FORMAT` in shared/core): the server refuses older files.
 *
 * `pnpm --filter @aywabayan/web tafsir-index`, once `@aywabayan/core` is built. The pack is build/quran-pack, or the
 * one QURAN_PACK_DIR names.
 */
import { existsSync, mkdirSync, readFileSync, rmSync, statSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { DatabaseSync } from "node:sqlite";
import { TafsirIndexWriter, TafsirTextSearch, tafsirIndexFormat } from "@aywabayan/core";

const web = join(import.meta.dirname, "..");
const pack = resolve(web, process.env.QURAN_PACK_DIR || "../../build/quran-pack");
const root = existsSync(join(pack, "quran-study.db")) ? pack : join(pack, "quran-data");
const source = join(web, "../../shared/ui/src/commonMain/composeResources/files/search");
const study = join(root, "quran-study.db");
if (!existsSync(study)) {
  console.error(`No data pack at ${root}: quran-study.db is missing.`);
  process.exit(1);
}

const folder = join(root, "tafsir-search");
mkdirSync(folder, { recursive: true });
// Written last: a folder without it is one that was never finished, and the server leaves it alone.
const manifest = join(folder, "manifest.json");
rmSync(manifest, { force: true });

let total = 0;
function write(name, data) {
  writeFileSync(join(folder, name), data);
  total += data.length;
  console.log(`${name}\t${(data.length / 1024 / 1024).toFixed(1)} MB`);
}

const texts = Object.fromEntries(
  ["dictionary.txt", "topics.tsv"].map((name) => [name, readFileSync(join(source, name), "utf8")]),
);
for (const [name, text] of Object.entries(texts)) write(name, Buffer.from(text));
const engine = new TafsirTextSearch(texts["dictionary.txt"], texts["topics.tsv"], null);
write("topics.index", engine.topicsIndexBytes);
write("topic-names.index", engine.topicNamesBytes);

const db = new DatabaseSync(study, { readOnly: true });
const books = db.prepare("SELECT book FROM tafsir_book ORDER BY book").all();
const entries = db.prepare("SELECT ayah_key, text FROM tafsir WHERE book=? ORDER BY ayah_key");
for (const { book } of books) {
  const writer = new TafsirIndexWriter();
  for (const { ayah_key: key, text } of entries.iterate(book))
    writer.add(Math.floor(key / 1000), key % 1000, text);
  write(`${book}.index`, writer.build());
}
writeFileSync(
  manifest,
  JSON.stringify({
    format: tafsirIndexFormat(),
    // The passages an index numbers are those of this very database.
    studyBytes: statSync(study).size,
    books: books.map(({ book }) => book),
  }),
);
console.log(`${folder}: ${(total / 1024 / 1024).toFixed(1)} MB`);
