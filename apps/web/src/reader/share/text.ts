/**
 * What the share page sends, as plain functions the page and the tests share: the ayahs in a chosen script, the
 * text with its reference and tafsir, and the limits past which a range is too long to send. A port of native
 * `study/share/AyahShareText.kt` and `AyahShareUiState`, with the same limits, so that a range one app refuses the
 * other refuses too.
 */
import { formatNumber } from "@/lib/format";
import { partialDiacritics, withoutDiacritics } from "@/lib/quran";
import { parseStudyText, present } from "../study/text";

/** «الرسم العثماني», «تشكيل كامل», «تشكيل جزئي» or «بلا تشكيل»: how the ayahs are spelled when sent as text. */
export const scripts = ["uthmani", "full", "partial", "none"] as const;
export type Script = (typeof scripts)[number];

/** One ayah as the share page reads it from the pack. */
export interface ShareAyah {
  ayah: number;
  /** The page the ayah starts on, where the bundled tafsirs are read. */
  page: number;
  uthmani: string;
  /** The imla'i text, every vowel written; missing when only the offline index could be read. */
  imlaei?: string;
}

/** The tafsir sent after the ayahs: the book's name and its raw text (study markup) of each ayah it covers. */
export interface ShareTafsir {
  name: string;
  texts: Record<number, string>;
}

/** About two mushaf pages (1,150 characters each on average); the longest ayah, 2:282, has 1,188. */
export const imageTextLimit = 2_400;

/** As on the phones, where it stays well under what an Android intent may carry; long tafsirs pass it quickly. */
export const textLimit = 100_000;

/** [ayah]'s text in [script]: the Uthmani text, or the imla'i text with all, some or none of its vowels. */
export function inScript(ayah: ShareAyah, script: Script): string {
  if (script === "uthmani" || ayah.imlaei === undefined) return ayah.uthmani;
  if (script === "full") return ayah.imlaei;
  return script === "partial" ? partialDiacritics(ayah.imlaei) : withoutDiacritics(ayah.imlaei);
}

/** «البقرة: ٦٧», or «الأعراف: ٥٣-٥٥» for several ayahs of one surah. */
export function rangeReference(surahName: string, first: number, last: number): string {
  const start = `${surahName}: ${formatNumber(first)}`;
  return first === last ? start : `${start}-${formatNumber(last)}`;
}

/**
 * The text shared for [ayahs] of [surahName] (one surah, in order): the ayahs between ornate brackets in [script],
 * then the reference, «﴿…﴾ [البقرة: ٦٧]». Several ayahs are numbered «(٦٧)» after each, and referenced as a range
 * «[البقرة: ٦٧-٦٩]». A [tafsir] follows under its book's name, one paragraph an ayah, numbered as the ayahs are;
 * ayahs it has no entry for are left out of it.
 */
export function shareText(
  ayahs: ShareAyah[],
  surah: { number: number; name: string },
  script: Script,
  tafsir?: ShareTafsir,
): string {
  const first = ayahs[0];
  const last = ayahs.at(-1);
  if (!first || !last) throw new Error("Nothing to share");
  const numbered = ayahs.length > 1;
  const quote = ayahs
    .map((ayah) => {
      const text = inScript(ayah, script);
      return numbered ? `${text} (${formatNumber(ayah.ayah)})` : text;
    })
    .join(" ");
  let text = `﴿${quote}﴾ [${rangeReference(surah.name, first.ayah, last.ayah)}]`;
  const notes = tafsir
    ? ayahs.flatMap((ayah) => {
        const raw = tafsir.texts[surah.number * 1000 + ayah.ayah];
        const plain = raw && present(raw) ? plainStudyText(raw) : "";
        return plain ? [{ ayah: ayah.ayah, plain }] : [];
      })
    : [];
  if (tafsir && notes.length) {
    text += `\n\n${tafsir.name}:`;
    for (const { ayah, plain } of notes) {
      text += `\n\n${numbered ? `(${formatNumber(ayah)}) ` : ""}${plain}`;
    }
  }
  return text;
}

/**
 * Study text as plain text for another app: the markup gone, quotations kept between their ornate brackets and
 * footnotes left out, as a chat message has nowhere to put them.
 */
export function plainStudyText(raw: string): string {
  return parseStudyText(raw)
    .runs.filter((run) => run.kind !== "footnote")
    .map((run) => run.text)
    .join("")
    .trim();
}

/** The image would be too tall to send: more text than about two mushaf pages. */
export function imageTooLong(ayahs: ShareAyah[]): boolean {
  return ayahs.reduce((sum, ayah) => sum + ayah.uthmani.length, 0) > imageTextLimit;
}

/**
 * The ayahs a picture can hold. A longer range shows its start only, under the warning that it cannot be shared,
 * rather than laying out and drawing pages of text again on every step of the range.
 */
export function fittingAnImage(ayahs: ShareAyah[]): ShareAyah[] {
  let characters = 0;
  const fitting = ayahs.filter((ayah) => {
    characters += ayah.uthmani.length;
    return characters <= imageTextLimit;
  });
  return fitting.length ? fitting : ayahs.slice(0, 1);
}

/** The first words of an ayah, enough to see how it is spelled. */
export function sample(text: string): string {
  return text.split(" ").slice(0, 4).join(" ");
}

/** «aywabayan-7-53-55»: where the receiving app shows a file name, it says which ayahs it holds. */
export function fileName(surah: number, first: number, last: number): string {
  return `aywabayan-${surah}-${first}${first === last ? "" : `-${last}`}`;
}

/** The range after moving its first ayah to [ayah]: the last one comes along when it would come before. */
export function withFirst(range: [number, number], ayah: number, count: number): [number, number] {
  const first = Math.min(Math.max(ayah, 1), count);
  return [first, Math.max(first, range[1])];
}

/** The range after moving its last ayah to [ayah]: the first one comes along when it would come after. */
export function withLast(range: [number, number], ayah: number, count: number): [number, number] {
  const last = Math.min(Math.max(ayah, 1), count);
  return [Math.min(range[0], last), last];
}
