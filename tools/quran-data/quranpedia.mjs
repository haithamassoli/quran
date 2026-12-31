#!/usr/bin/env node
/**
 * Makes our own copy of a book of الموسوعة القرآنية, for one whose dump is far larger than its text:
 *
 *     pnpm --filter @aywabayan/core build
 *     node tools/quran-data/quranpedia.mjs 10322 /path/to/scratch build/quran-pack/quran-data/quran-core.db
 *
 * The number is the book's `webId`. The dump is downloaded into the scratch directory, outside the repository, unless
 * it is there. The apps' own import (`QuranpediaImport` in shared/core) turns it into passages, so the file holds what
 * they would have made of the dump. It gets the name the catalog gives the book, a surah on every line (`HostedTafsir`),
 * and the same dump makes the same file. The script stops unless the book covers the ayahs the catalog says.
 *
 * The dumps are free to use inside apps. Publishing one again, as a file to download is, asks for the credit and the
 * version, which stand at the beginning of the first line (the apps skip them), and for a current copy.
 */
import {
  createReadStream,
  createWriteStream,
  existsSync,
  renameSync,
  writeFileSync,
} from "node:fs";
import { basename, join } from "node:path";
import { DatabaseSync } from "node:sqlite";
import { Readable } from "node:stream";
import { pipeline } from "node:stream/promises";
import { constants, createGunzip, gzipSync } from "node:zlib";
import {
  hostedTafsirUrl,
  TafsirDump,
} from "../../shared/core/build/dist/js/productionLibrary/aywabayan-core.mjs";

const [book, scratch, core] = process.argv.slice(2);
if (!core) fail("Usage: node tools/quran-data/quranpedia.mjs <webId> <scratch> <quran-core.db>");
const url = hostedTafsirUrl(Number(book));
if (!url) fail(`The catalog names no copy of our own of ${book}`);

const db = new DatabaseSync(core, { readOnly: true });
const ayahs = db.prepare("SELECT text_plain FROM ayah ORDER BY ayah_key").all();
db.close();
const dump = new TafsirDump(
  Number(book),
  ayahs.map((ayah) => ayah.text_plain),
);

const packed = join(scratch, basename(dump.url));
if (!existsSync(packed)) {
  const response = await fetch(dump.url);
  if (!response.ok) fail(`${dump.url}: ${response.status}`);
  await pipeline(Readable.fromWeb(response.body), createWriteStream(`${packed}.part`));
  renameSync(`${packed}.part`, packed);
}

let head = "";
for await (const piece of createReadStream(packed).pipe(createGunzip())) {
  if (!head) head = piece.toString("utf8");
  dump.feed(new Int8Array(piece.buffer, piece.byteOffset, piece.length));
}
// The licence is the first thing in a dump.
const version = /^\{"license":\{.*?"version":"(\d{4}-\d\d-\d\d)"/s.exec(head)?.[1];
if (!version) fail("The dump does not say its version");
const source = {
  name: "الموسوعة القرآنية Quranpedia.net",
  url: "https://quranpedia.net",
  dump: dump.url,
  version,
};

let covered = 0;
const lines = dump.chapters().map(({ surah, starts, texts, ayahs, reads }) => {
  const passages = Object.fromEntries(starts.map((ayah, i) => [ayah, texts[i]]));
  const verses = Object.fromEntries(ayahs.map((ayah, i) => [ayah, reads[i]]));
  for (const ayah of ayahs) if (!passages[verses[ayah]]?.trim()) fail(`No text: ${surah}:${ayah}`);
  covered += ayahs.length;
  return `${JSON.stringify({ ...(surah === 1 && { source }), surah, passages, verses })}\n`;
});
if (covered !== dump.ayahCount) fail(`${covered} ayahs, and the catalog says ${dump.ayahCount}`);
// The web app counts the surahs of a book it installs.
if (lines.length !== 114) fail(`${lines.length} surahs`);

const file = join(scratch, basename(url));
const bytes = gzipSync(lines.join(""), { level: constants.Z_BEST_COMPRESSION });
writeFileSync(file, bytes);
console.log(`${file}: ${bytes.length} bytes, ${covered} ayahs, version ${version} of the dump`);

function fail(problem) {
  console.error(problem);
  process.exit(1);
}
