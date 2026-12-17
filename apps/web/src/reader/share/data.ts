/**
 * Where the share page reads its texts. A surah's ayahs, in both spellings, come from `/api/share/[surah]` once and
 * are kept for the visit, so stepping through a range asks nothing more. Offline, where that route is not cached,
 * the reader's offline search index still gives the Uthmani text: the image and an Uthmani text can be shared, the
 * other scripts wait for the network. That fallback is never kept, so the next opening asks the network again.
 *
 * Tafsirs are read the way the tafsir mode reads them: the bundled books by page from the mushaf route, downloaded
 * ones from the browser's database.
 */
import { readData } from "../data";
import type { SearchEntry } from "../search";
import { readInstalled } from "../study/downloads";
import type { ReaderPage } from "../types";
import type { ShareAyah } from "./text";

export interface SurahTexts {
  ayahs: ShareAyah[];
  /** The basmala above the first ayah, except for al-Fatiha and at-Tawbah. */
  basmala?: string;
}

/** The full texts of the surahs fetched in this visit, and those being fetched. */
const surahs = new Map<number, Promise<SurahTexts>>();

export function surahTexts(surah: number): Promise<SurahTexts> {
  let texts = surahs.get(surah);
  if (!texts) {
    texts = fetchSurah(surah);
    // A failure is not kept: the next opening tries again.
    texts.catch(() => surahs.delete(surah));
    surahs.set(surah, texts);
  }
  return texts.catch(() => offlineSurah(surah));
}

/** Whether [texts] are the offline fallback, without the other scripts: asked again once the network is back. */
export const partial = (texts: SurahTexts) => !texts.ayahs[0]?.imlaei;

async function fetchSurah(surah: number): Promise<SurahTexts> {
  const response = await fetch(`/api/share/${surah}`);
  if (!response.ok) throw new Error(String(response.status));
  return response.json();
}

async function offlineSurah(surah: number): Promise<SurahTexts> {
  const index = await readData<SearchEntry[]>("lookup");
  const ayahs = index
    .filter((entry) => entry.surah === surah)
    .map(({ ayah, page, text }) => ({ ayah, page, uthmani: text }));
  if (!ayahs.length) throw new Error("No texts");
  const basmala =
    surah === 1 || surah === 9 ? undefined : index.find((entry) => entry.key === 1001)?.text;
  return { ayahs, basmala };
}

/**
 * The texts [book] has for [ayahs] of [surah], by ayah key. The bundled books (1 to 6) are read page by page, the
 * downloaded ones from the browser.
 */
export async function rangeTafsir(
  book: number,
  surah: number,
  ayahs: ShareAyah[],
  signal: AbortSignal,
): Promise<Record<number, string>> {
  if (book > 6) {
    // `readInstalled` reads what a page needs from a page: its ayahs.
    const page: ReaderPage = {
      page: 0,
      juz: 0,
      surahs: [surah],
      ayahs: ayahs.map((a) => ({
        key: surah * 1000 + a.ayah,
        surah,
        ayah: a.ayah,
        page: a.page,
        text: a.uthmani,
        section: 0,
      })),
      words: [],
      lines: [],
      markers: [],
      rects: [],
      headers: [],
    };
    return readInstalled(book, page);
  }
  const pages = [...new Set(ayahs.map((a) => a.page))];
  const texts = await Promise.all(
    pages.map((page) => readData<Record<number, string>>(`tafsir/${book}/${page}`, signal)),
  );
  const keys = new Set(ayahs.map((a) => surah * 1000 + a.ayah));
  return Object.fromEntries(
    texts.flatMap((text) => Object.entries(text)).filter(([key]) => keys.has(Number(key))),
  );
}
