import { Amiri, IBM_Plex_Sans_Arabic } from "next/font/google";

/*
 * Shared by the root layout and global-error.tsx, which renders its own document when the layout fails.
 *
 * Both faces are under the SIL Open Font License.
 * Amiri: a revival of the Bulaq Press naskh, used for surah names and headings.
 * IBM Plex Sans Arabic: the interface face; one design covers Arabic and Latin.
 */
/*
 * Preloads compete with the reader's own first requests (boot.tsx), so only the interface face's Arabic files are
 * preloaded: the reader's bars and sheets are written in it. Amiri is not on the reader's first screen (the site
 * header that uses it is hidden there, and the mushaf has its own face), so it loads when a heading needs it. The
 * Latin files load the same way, for the rare Latin text. `subsets` only chooses what is preloaded: every subset's
 * @font-face rule is still in the stylesheet.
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
  subsets: ["arabic"],
  weight: ["400", "500", "600"],
  display: "swap",
});

/** The class names that define the two faces' CSS variables, for `<html>`. */
export const fontVariables = `${ui.variable} ${naskh.variable}`;
