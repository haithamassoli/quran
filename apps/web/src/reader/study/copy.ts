import { formatNumber } from "@/lib/format";
import { parseStudyText } from "./text";

// The texts «نسخ الآية» and «نسخ النص» put on the clipboard, as the native app writes them
// (shared/ui `study/tafsir/TafsirCopy.kt`). Unlike a share, which drops the footnotes, a copy keeps them: it goes
// into the reader's own notes, where the source's references matter.

/** «﴿…﴾ [البقرة: ٦٧]»: the ayah between its ornate brackets, then its [reference]. */
export function ayahCopyText(text: string, reference: string) {
  return `﴿${text}﴾ [${reference}]`;
}

/**
 * The whole entry of the tafsir [title] for an ayah: the ayah when its [ayahText] is known (its [reference] alone
 * otherwise), the name of the tafsir, then its text from [raw] ([copiedStudyText]).
 */
export function tafsirCopyText(
  ayahText: string | undefined,
  reference: string,
  title: string,
  raw: string,
) {
  const head = ayahText ? ayahCopyText(ayahText, reference) : `[${reference}]`;
  return `${head}\n\n${title}:\n\n${copiedStudyText(raw)}`;
}

/**
 * Study text as plain text: the markup gone, quotations kept between their ornate brackets, and each footnote a
 * numbered marker «[١]» where it stands, with the notes listed under the text in the same order, as the page shows
 * them. A note's own markup («{وإياك نستعين}» in a footnote of al-Saadi) is flattened the same way as the text's.
 */
export function copiedStudyText(raw: string) {
  const { runs, notes } = parseStudyText(raw);
  const text = runs
    .map((run) => (run.kind === "footnote" ? `[${run.text}]` : run.text))
    .join("")
    .trim();
  const listed = notes
    .map((note, index) => `[${formatNumber(index + 1)}] ${plainText(note)}`)
    .join("\n");
  return listed ? `${text}\n\n${listed}` : text;
}

/** A footnote's text without its markup; a footnote holds none of its own. */
export function plainText(raw: string) {
  return parseStudyText(raw)
    .runs.map((run) => run.text)
    .join("");
}
