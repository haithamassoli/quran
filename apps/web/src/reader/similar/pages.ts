import { PassageIndex } from "@/lib/quran";
import type { Ayah } from "../types";

/** What «المتشابهات» shows of the ayahs of one page, whose cards the browser then makes without the whole table. */
export interface SimilarPage {
  /** The entries of the scholars' table that name one of them, in its order. */
  table: string;
  /**
   * They, the ayahs those entries name, and what the wording suggests. The ayah after each as well: a comparison of two
   * with the same words asks which comes next.
   */
  ayahs: Ayah[];
  /** By the key of an ayah of the page, the ayahs whose wording is close to its own, the closest first. */
  matches: Record<number, number[]>;
}

/** The ayahs that a row of similar.tsv names in its second column: `surah:ayah`, and their words after that. */
const named = (row: string) =>
  (row.split("\t")[1] ?? "").split(",").map((place) => {
    const [surah, ayah] = place.split("/")[0]?.split(":") ?? [];
    return Number(surah) * 1000 + Number(ayah);
  });

/**
 * Makes the answer for a page from [rows], the ayahs of the Quran, and the rows of the [table]. Only the server does: to
 * read the wording of the whole Quran is what a phone should not have to do for one ayah.
 */
export function similarPages(rows: Ayah[], table: string[]) {
  const index = new PassageIndex(rows.map(({ text }) => text));
  const at = new Map(rows.map(({ key }, i) => [key, i]));
  const entries = table
    .filter((row) => row && !row.startsWith("#"))
    .map((row) => ({ row, keys: named(row) }));
  return (page: number): SimilarPage => {
    const here = new Set(rows.filter((row) => row.page === page).map(({ key }) => key));
    const own = entries.filter(({ keys }) => keys.some((key) => here.has(key)));
    const matches: SimilarPage["matches"] = {};
    for (const key of here) {
      const close = index.matches(at.get(key) ?? 0).flatMap((i) => rows[i]?.key ?? []);
      if (close.length) matches[key] = close;
    }
    const shown = [...here, ...own.flatMap(({ keys }) => keys), ...Object.values(matches).flat()];
    const wanted = new Set(shown.flatMap((key) => [key, key + 1]));
    return {
      table: own.map(({ row }) => row).join("\n"),
      ayahs: rows.filter(({ key }) => wanted.has(key)),
      matches,
    };
  };
}
