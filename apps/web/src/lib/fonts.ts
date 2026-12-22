import { Amiri, IBM_Plex_Sans_Arabic } from "next/font/google";

/*
 * Shared by the root layout and global-error.tsx, which renders its own document when the layout fails.
 *
 * Both faces are under the SIL Open Font License.
 * Amiri: a revival of the Bulaq Press naskh, used for surah names and headings.
 * IBM Plex Sans Arabic: the interface face; one design covers Arabic and Latin.
 */
/*
 * Neither face is preloaded: a preload goes ahead of the page the reader is waiting for (boot.tsx), at the highest
 * priority, and the interface face alone is 100 KB. Its files load as the first text written in them is laid out,
 * which on a first visit is the reader's controls, after the page (what shows or hides before that keeps to the
 * system's font: the loading line in reader.tsx, `.sr-only` in globals.css). Amiri waits for a heading that needs
 * it; the mushaf has its own face.
 */
const naskh = Amiri({
  variable: "--font-naskh-face",
  subsets: ["arabic", "latin"],
  weight: ["400", "700"],
  display: "swap",
  preload: false,
});

const ui = IBM_Plex_Sans_Arabic({
  variable: "--font-ui",
  subsets: ["arabic", "latin"],
  weight: ["400", "500", "600"],
  display: "swap",
  preload: false,
});

/** The class names that define the two faces' CSS variables, for `<html>`. */
export const fontVariables = `${ui.variable} ${naskh.variable}`;
