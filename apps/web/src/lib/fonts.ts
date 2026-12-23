import { Amiri } from "next/font/google";
import localFont from "next/font/local";

/*
 * Shared by the root layout and global-error.tsx, which renders its own document when the layout fails.
 *
 * Thmanyah Sans: the interface face, for everything that is not Quran text; one design covers Arabic and Latin. The
 * files are the publisher's own: its licence allows no change to them, a subset included. The three weights are the
 * ones the styles ask for; there is no 600, and a semibold text takes the bold file.
 * Amiri: a revival of the Bulaq Press naskh, under the SIL Open Font License. Quran text in the everyday spelling,
 * which the mushaf's own face does not draw (the tafsirs' quotations, the sheet «مشاركة»), and any sign that face
 * lacks.
 */
/*
 * Neither face is preloaded: a preload goes ahead of the page the reader is waiting for (boot.tsx), at the highest
 * priority, and each file of the interface face is 78 KB. Its files load as the first text written in them is laid
 * out, which on a first visit is the reader's controls, after the page (what shows or hides before that keeps to the
 * system's font: the loading line in reader.tsx, `.sr-only` in globals.css). Amiri waits for a text that needs
 * it; the mushaf has its own face.
 */
const naskh = Amiri({
  variable: "--font-naskh-face",
  subsets: ["arabic", "latin"],
  weight: "400",
  display: "swap",
  preload: false,
});

const ui = localFont({
  variable: "--font-ui",
  src: [
    { path: "./thmanyah/thmanyahsans-Regular.woff2", weight: "400" },
    { path: "./thmanyah/thmanyahsans-Medium.woff2", weight: "500" },
    { path: "./thmanyah/thmanyahsans-Bold.woff2", weight: "700" },
  ],
  display: "swap",
  preload: false,
});

/** The class names that define the two faces' CSS variables, for `<html>`. */
export const fontVariables = `${ui.variable} ${naskh.variable}`;
