import { existsSync } from "node:fs";
import { join, resolve } from "node:path";
import { DatabaseSync, type SQLInputValue } from "node:sqlite";
import { setTimeout as pause } from "node:timers/promises";
import { normalizeArabic } from "@/lib/quran";
import type { SearchEntry } from "./search";
import type { TafsirAnswer, TafsirQuery, Unavailable } from "./tafsir-search/query";
import { PackTafsirSearch, readDictionary } from "./tafsir-search/server";
import type { Ayah, Catalog, ReaderPage, SurahFacts } from "./types";

// Only the server opens the two read-only databases. No pack files are copied into Next's static output.
export function packRoot() {
  // The server resolves the pack at runtime so deployments can mount it separately.
  const root = resolve(
    /* turbopackIgnore: true */ process.env.QURAN_PACK_DIR || "../../build/quran-pack",
  );
  return existsSync(join(root, "quran-core.db")) ? root : join(root, "quran-data");
}

/**
 * The headers of what the pack answers. A browser keeps a response for a day. In the week after that it still uses it
 * at once and asks for its successor meanwhile, so that a reader who comes back the next morning, or to al-Kahf the
 * next Friday, waits for no data. After a new pack such a reader sees the old answer once more, and code that reads an
 * answer may be given last week's shape of it, as it may by an installed mushaf (offline.tsx).
 *
 * Vercel's own cache may keep it until the next deployment, which starts with an empty one and brings its pack with it:
 * an answer that only the function can give, a tafsir or a word's study, then rarely waits for the function again,
 * rather than once a day. Without a header of its own Vercel would take `stale-while-revalidate` for itself and hide
 * it from the browser.
 */
export const packHeaders = {
  "Cache-Control": "public, max-age=86400, stale-while-revalidate=604800",
  "Vercel-CDN-Cache-Control": "max-age=31536000",
};

let opened: Pack | undefined;
/** The server's pack, opened once; undefined as long as there is none. */
export function openPack() {
  if (!opened) {
    const root = packRoot();
    if (existsSync(join(root, "quran-core.db")) && existsSync(join(root, "quran-study.db")))
      opened = new Pack(root);
  }
  return opened;
}

function rows<T>(db: DatabaseSync, sql: string, ...args: SQLInputValue[]) {
  return db.prepare(sql).all(...args) as T[];
}
const ayahFields = "ayah_key AS key, surah, ayah, page, text_uthmani AS text, section";
const wordDetails = `SELECT w.*, m.body meaning, i.body irab, s.body sarf, r.body rasm, q.body qiraat, n.body qiraat_note
FROM word w LEFT JOIN word_text m ON w.meaning_id=m.id LEFT JOIN word_text i ON w.irab_id=i.id
LEFT JOIN word_text s ON w.sarf_id=s.id LEFT JOIN word_text r ON w.rasm_id=r.id
LEFT JOIN word_text q ON w.qiraat_id=q.id LEFT JOIN word_text n ON w.qiraat_note_id=n.id`;

/** Long enough for a request that waits to be read and answered. */
const PAUSE_MS = 20;

export class Pack {
  private core: DatabaseSync;
  private study: DatabaseSync;
  private index?: SearchEntry[];
  /** Null once it was looked for and is not there. */
  private tafsirs?: PackTafsirSearch | null;
  private prepared = false;

  constructor(private root: string) {
    this.core = new DatabaseSync(join(root, "quran-core.db"), { readOnly: true });
    this.study = new DatabaseSync(join(root, "quran-study.db"), { readOnly: true });
  }

  catalog(): Catalog {
    return {
      surahs: rows(
        this.core,
        "SELECT surah,name_ar name,start_page page,end_page AS [end],ayah_count count,title_code_point title,revelation_place place FROM surah ORDER BY surah",
      ),
      juz: rows(this.core, "SELECT juz,name_ar name,page,surah,ayah FROM juz ORDER BY juz"),
      quarters: rows(
        this.core,
        "SELECT quarter,title_ar name,page,surah,ayah,juz FROM quarter ORDER BY quarter",
      ),
      books: rows(
        this.study,
        "SELECT book,name_ar name,author_ar author FROM tafsir_book ORDER BY book",
      ),
      pages: rows<{ ayahs: number }>(
        this.core,
        "SELECT COUNT(ayah_key) ayahs FROM page LEFT JOIN ayah USING (page) GROUP BY page ORDER BY page",
      ).map(({ ayahs }) => ayahs),
    };
  }

  page(page: number): ReaderPage | undefined {
    const info = this.core.prepare("SELECT juz,header_surahs FROM page WHERE page=?").get(page);
    if (!info) return;
    const words = this.core
      .prepare(
        "SELECT surah*1000000+ayah*1000+word key,surah,ayah,word,line,left,right FROM word_box WHERE page=? ORDER BY line,pos",
      )
      .all(page);
    const texts = this.words(words.map((w) => Number(w.key)));
    return {
      page,
      juz: Number(info.juz),
      surahs: String(info.header_surahs).split(",").map(Number),
      ayahs: rows(this.core, `SELECT ${ayahFields} FROM ayah WHERE page=? ORDER BY ayah_key`, page),
      words: words.map((w) => ({ ...w, text: texts[Number(w.key)] })) as ReaderPage["words"],
      lines: rows(
        this.core,
        "SELECT line,type,is_empty empty FROM page_line WHERE page=? ORDER BY line",
        page,
      ),
      markers: rows(
        this.core,
        "SELECT ayah_key key,line,center_x x,center_y y FROM ayah_marker WHERE page=? ORDER BY ayah_key",
        page,
      ),
      rects: rows(
        this.core,
        "SELECT ayah_key key,line,left,right FROM ayah_rect WHERE page=?",
        page,
      ),
      headers: rows(this.core, "SELECT surah,line,center_y y FROM surah_header WHERE page=?", page),
    };
  }

  words(keys: number[]): Record<number, string> {
    const records = this.study
      .prepare(`SELECT word_key,text FROM word WHERE word_key IN (${keys.map(() => "?")})`)
      .all(...keys);
    return Object.fromEntries(records.map((w) => [w.word_key, w.text]));
  }

  /** Every ayah, as the pages have them. */
  ayahs(): Ayah[] {
    return rows(this.core, `SELECT ${ayahFields} FROM ayah ORDER BY ayah_key`);
  }

  /** What each quarter begins with, from the first on. */
  quarterTexts(): string[] {
    return rows<{ text: string }>(
      this.core,
      "SELECT start_text text FROM quarter ORDER BY quarter",
    ).map(({ text }) => text);
  }

  /** What the card of each surah says of it, from the first on. */
  surahFacts(): SurahFacts[] {
    return rows(
      this.study,
      "SELECT revelation_order [order],COALESCE(goals,'') goal FROM surah_study ORDER BY surah",
    );
  }

  searchIndex() {
    // The pack folds only alef. Apply the shared normalization once per server process.
    this.index ??= rows<SearchEntry>(
      this.core,
      `SELECT ${ayahFields},text_plain AS normalized FROM ayah ORDER BY ayah_key`,
    ).map((row) => ({ ...row, normalized: normalizeArabic(row.normalized) }));
    return this.index;
  }

  /** The search in the text of the tafsirs, whose indexes are read at the first question. */
  async searchTafsirs(query: TafsirQuery): Promise<TafsirAnswer | Unavailable> {
    if (this.tafsirs === undefined)
      this.tafsirs = PackTafsirSearch.open(this.root, this.core, this.study) ?? null;
    return this.tafsirs ? this.tafsirs.answer(query) : { unavailable: true };
  }

  /**
   * Does once what the first searches of a process wait for, several times the work of the next ones. The ayahs come
   * first, and a search that arrives meanwhile is answered in the pause, before the work for the tafsirs.
   */
  async prepareSearches() {
    if (this.prepared) return;
    this.prepared = true;
    this.searchIndex();
    await pause(PAUSE_MS);
    // Any word that is found: the first search also reads the names of the subjects.
    await this.searchTafsirs({ text: "الصبر", surah: 0, widened: true, offset: 0 });
  }

  dictionary() {
    return readDictionary(this.root);
  }

  tafsir(book: number, page: number) {
    const keys = this.core
      .prepare("SELECT ayah_key FROM ayah WHERE page=?")
      .all(page)
      .map((row) => Number(row.ayah_key));
    const query =
      book > 0
        ? "SELECT ayah_key,text FROM tafsir WHERE book=? AND"
        : `SELECT ayah_key,${book === 0 ? "irab" : "nozool"} text FROM ayah_study WHERE`;
    const records = this.study
      .prepare(`${query} ayah_key IN (${keys.map(() => "?")})`)
      .all(...(book > 0 ? [book, ...keys] : keys));
    return Object.fromEntries(
      records.filter((row) => row.text).map((row) => [row.ayah_key, row.text]),
    );
  }

  // Each segment has its own cache key. A single word should never fetch
  // an entire surah's study, even for an ayah shared by many words.
  details(segment: string, key: number) {
    if (segment === "word") {
      const word = this.study.prepare(`${wordDetails} WHERE word_key=?`).get(key);
      return word && { word };
    }
    if (segment === "ayah") {
      // word_key packs the ayah ID and a three-digit position. Use the primary
      // key range instead of scanning the word table for each selected ayah.
      const words = this.study
        .prepare(
          `SELECT text, qiraat, sarf, irab FROM (${wordDetails}
           WHERE word_key BETWEEN ? AND ? ORDER BY word_key)`,
        )
        .all(key * 1000 + 1, key * 1000 + 999);
      if (!words.length) return;
      const ayah = this.study.prepare("SELECT * FROM ayah_study WHERE ayah_key=?").get(key);
      return { words, ayah: ayah ?? null };
    }
    if (segment === "page") {
      const benefits = this.study
        .prepare("SELECT text FROM page_benefit WHERE page=? ORDER BY position")
        .all(key)
        .map((row) => row.text);
      return benefits.length ? { benefits } : undefined;
    }
    if (segment === "surah") {
      const surah = this.study.prepare("SELECT * FROM surah_study WHERE surah=?").get(key);
      return surah && { surah };
    }
  }
}
