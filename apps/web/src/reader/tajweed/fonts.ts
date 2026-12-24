/**
 * The coloured page fonts of the tajweed mushaf in the browser, as native `TajweedFonts` does: each page's QCF 4
 * font (qcf.ts loads, verifies and caches it, and shares the download with the ordinary page's plain face),
 * recoloured for the theme in its palette and registered as a face of its own per page and theme.
 */
import { pageFaces, type QcfPage } from "../qcf";
import { applyPalette, type Focus } from "./layout";

// The pager mounts three views, six pages in a spread. A change of focus needs the faces they hold until the new ones
// are ready, the new ones, and those of the two neighbours.
const CAPACITY = 16;

/** A page's colours: `night` picks the dark rule colours, `ink` the plain letters, `focus` the rules in colour. */
export interface Theme {
  night: boolean;
  ink: string;
  focus: Focus;
}

/** A page's registered font and what the layout needs from it, the widths in em of its runs per line. */
export type ColouredPage = QcfPage;

/** COLRv1 draws the rules in layers; a browser without it would show plain letters, so it keeps the plain page. */
export function supportsColour() {
  return typeof CSS !== "undefined" && CSS.supports("font-tech(color-COLRv1)");
}

const pages = pageFaces(CAPACITY);
const keyOf = (page: number, theme: Theme) =>
  `${page}-${theme.night ? "night" : "day"}-${theme.ink.replace("#", "")}-${theme.focus}`;

/** Page `page` in `theme` as loaded lately, without waiting: a page turned back to shows its colours at once. */
export function cachedPage(page: number, theme: Theme) {
  return pages.cached(keyOf(page, theme));
}

/** Keeps page `page`'s face registered while it is on screen, however many a new theme or focus adds. */
export function holdPage(page: number, theme: Theme) {
  return pages.hold(keyOf(page, theme));
}

/**
 * Loads page `page` in `theme`; a failure is forgotten, so the next call tries again. A load evicted before it ends,
 * by newer pages, rejects with an `AbortError`.
 */
export function loadColouredPage(page: number, theme: Theme): Promise<ColouredPage> {
  const key = keyOf(page, theme);
  return pages.load(key, page, `qcf4-${key}`, (bytes, row) =>
    applyPalette(bytes, row.palette, theme.night, theme.ink, theme.focus),
  );
}
