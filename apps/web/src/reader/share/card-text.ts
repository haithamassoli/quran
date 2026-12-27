/** What a link card (card.ts) says of its place, in the words of messages/ar.json. */
import type { getTranslations } from "next-intl/server";
import type { Place } from "@/lib/address";
import { counted, formatNumber } from "@/lib/format";
import { listSurahs } from "@/lib/quran";

type Translator = Awaited<ReturnType<typeof getTranslations<never>>>;

/** The surahs that have an ayah on a page, or in a juz or a hizb, and the juz it starts in. */
export interface Span {
  first: number;
  last: number;
  juz: number;
}

function surah(number: number) {
  const found = listSurahs()[number - 1];
  if (!found) throw new Error(`No surah ${number}`);
  return found;
}

const range = (first: number, last: number) =>
  first === last ? formatNumber(first) : `${formatNumber(first)}–${formatNumber(last)}`;

/** The line above the ayahs of a card: «البقرة · الآية ٢٥٥». */
export function ayahsLabel(t: Translator, place: Extract<Place, { kind: "ayahs" }>): string {
  return t("LinkCard.ayahs", {
    name: surah(place.number).nameArabic,
    count: place.last - place.first + 1,
    first: formatNumber(place.first),
    last: formatNumber(place.last),
  });
}

/** The title of a card without ayahs, which is the place that was shared, and the line below it. */
export function cardText(t: Translator, place: Place, span: Span | undefined) {
  if (place.kind === "surah") {
    const { nameArabic, ayahCount, revelationPlace } = surah(place.number);
    return {
      title: t("Surah.name", { name: nameArabic }),
      // The dot between two words: before a number it would read as its zero, which the face draws alike.
      detail: `${t("Surah.ayahs", counted(ayahCount))} · ${t(`Surah.revelation.${revelationPlace}`)}`,
    };
  }
  if (place.kind === "ayahs") {
    const name = surah(place.number).nameArabic;
    return {
      title: `${name} ${range(place.first, place.last)}`,
      detail: t("LinkCard.ayahsOf", { name, ...counted(place.last - place.first + 1) }),
    };
  }
  const title = t(`PlacePage.${place.kind}`, { number: formatNumber(place.number) });
  if (!span) return { title };
  const [first, last] = [surah(span.first).nameArabic, surah(span.last).nameArabic];
  const surahs =
    first === last ? t("Surah.name", { name: first }) : t("LinkCard.surahs", { first, last });
  return {
    title,
    detail:
      place.kind === "page"
        ? `${surahs} · ${t("PlacePage.juz", { number: formatNumber(span.juz) })}`
        : surahs,
  };
}
