// Exports the page geometry of the Ayah app's quran.realm to the JSON that build_data.py reads.
//
// usage: node dump.cjs <quran.realm> <out.json>
//
// Realm upgrades the file format of any database it opens, so the input is copied to a temporary
// directory first and only the copy is opened. The input file is never modified.
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const Realm = require("realm");

const EDITIONS = ["1441", "1405"];
const hex = (text) => [...(text ?? "")].map((c) => c.codePointAt(0).toString(16));

function verse(v) {
  const out = {
    id: v.verseID,
    s: v.chapter.number,
    a: v.number,
    section: v.section ? v.section.identifier : null,
  };
  for (const ed of EDITIONS) {
    const marker = v[`marker${ed}`];
    const page = v[`page${ed}`];
    out[`p${ed}`] = page ? page.number : null;
    out[`m${ed}`] = marker
      ? {
          cp: marker.numberCodePoint,
          cps: hex(marker.numberCodePoint),
          line: marker.line,
          cx: marker.centerX,
          cy: marker.centerY,
        }
      : null;
    out[`h${ed}`] = [...v[`highlights${ed}`]].map((h) => ({ line: h.line, l: h.left, r: h.right }));
  }
  return out;
}

function dump(realm) {
  const key = (v) => `${v.chapter.number}:${v.number}`;
  const chapters = realm.objects("Chapter").sorted("number");
  const out = {
    verses: [...realm.objects("Verse").sorted("verseID")].map(verse),
    sections: [...realm.objects("Section").sorted("identifier")].map((s) => {
      const verses = [...s.verses].map(key);
      return { id: s.identifier, n: verses.length, first: verses[0], last: verses.at(-1) };
    }),
    chapterHeaders: {},
    pages: [...realm.objects("Page").sorted("number")].map((p) => ({
      n: p.number,
      isRight: p.isRight,
      part1441: p.header1441?.part ? p.header1441.part.arabicTitle : null,
      quarter1441: p.header1441?.quarter ? p.header1441.quarter.arabicTitle : null,
      chapters1441: p.header1441 ? [...p.header1441.chapters].map((c) => c.number) : null,
      quarter1405: p.header1405?.quarter ? p.header1405.quarter.arabicTitle : null,
    })),
    chapters: [...chapters].map((c) => ({
      n: c.number,
      title: c.title,
      ar: c.arabicTitle,
      cp: c.titleCodePoint,
      cps: hex(c.titleCodePoint),
    })),
    quarters: [...realm.objects("Quarter").sorted("identifier")].map((q) => ({
      id: q.identifier,
      hizb: q.hizbNumber,
      frac: q.hizbFraction,
      ar: q.arabicTitle,
      en: q.englishTitle,
    })),
    parts: [...realm.objects("Part").sorted("number")].map((p) => ({
      n: p.number,
      ar: p.arabicTitle,
      en: p.englishTitle,
    })),
  };
  for (const ed of EDITIONS) {
    out.chapterHeaders[ed] = [...chapters]
      .filter((c) => c[`header${ed}`])
      .map((c) => {
        const h = c[`header${ed}`];
        return { s: c.number, page: h.page.number, line: h.line, cx: h.centerX, cy: h.centerY };
      });
  }
  return out;
}

async function main() {
  const [input, output] = process.argv.slice(2);
  if (!input || !output) {
    console.error("usage: node dump.cjs <quran.realm> <out.json>");
    process.exit(2);
  }
  const work = fs.mkdtempSync(path.join(os.tmpdir(), "quran-realm-"));
  const copy = path.join(work, "quran.realm");
  fs.copyFileSync(input, copy);
  const realm = await Realm.open({ path: copy });
  try {
    const out = dump(realm);
    fs.writeFileSync(output, JSON.stringify(out));
    console.log(`wrote ${output}: ${out.verses.length} verses, ${out.sections.length} sections`);
  } finally {
    realm.close();
    fs.rmSync(work, { recursive: true, force: true });
  }
}

// Realm keeps native handles that hold the event loop open after close(), so exit explicitly.
main()
  .then(() => process.exit(0))
  .catch((error) => {
    console.error(error);
    process.exit(1);
  });
