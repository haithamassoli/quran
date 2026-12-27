import { createTranslator } from "next-intl";
import { expect, test } from "vitest";
import type { Place } from "@/lib/address";
import { listSurahs } from "@/lib/quran";
import messages from "../../../messages/ar.json";
import { ayahsLabel, cardText } from "./card-text";
import { titleGroup } from "./card-title";

const t = createTranslator({ locale: "ar", messages });
const box = { x: 600, y: 340, size: 160, maxWidth: 1080 };
/** The outlines of a title from the left to the right. */
const read = (text: string) =>
  [...titleGroup(text, box).svg.matchAll(/translate\((\d+)\)" d="([^"]+)"/g)]
    .sort(([, a], [, b]) => Number(a) - Number(b))
    .map(([, , path]) => path);

// A word without its outline would leave its links the site's own picture, and nothing else would tell.
test("every word of the titles has its outline", () => {
  const places: Place[] = [
    ...listSurahs().map(({ number }) => ({ kind: "surah" as const, number })),
    { kind: "page", number: 604 },
    { kind: "juz", number: 30 },
    { kind: "hizb", number: 60 },
    { kind: "ayahs", number: 3, first: 189, last: 200 },
  ];
  for (const title of [
    t("Site.name"),
    ...places.map((place) => cardText(t, place, undefined).title),
  ])
    expect(read(title).length, title).toBeGreaterThan(0);
});

test("a range reads from the right, each of its numbers from the left", () => {
  expect(read("طه ١٢–٣٤").slice(0, -1)).toEqual([..."٣٤–١٢"].flatMap(read));
});

test("a card says what was shared, and where it is", () => {
  const span = { first: 112, last: 114, juz: 30 };
  expect(cardText(t, { kind: "surah", number: 112 }, undefined).detail).toBe("٤ آيات · مكية");
  expect(cardText(t, { kind: "page", number: 604 }, span).detail).toBe(
    "من سورة الإخلاص إلى سورة الناس · الجزء ٣٠",
  );
  expect(cardText(t, { kind: "juz", number: 2 }, { first: 2, last: 2, juz: 2 }).detail).toBe(
    "سورة البقرة",
  );
  const ayahs = (first: number, last: number) =>
    ({ kind: "ayahs", number: 2, first, last }) as const;
  expect(cardText(t, ayahs(255, 257), undefined)).toEqual({
    title: "البقرة ٢٥٥–٢٥٧",
    detail: "٣ آيات من سورة البقرة",
  });
  expect(
    [ayahs(255, 255), ayahs(255, 256), ayahs(255, 257)].map((place) => ayahsLabel(t, place)),
  ).toEqual(["البقرة · الآية ٢٥٥", "البقرة · الآيتان ٢٥٥ و٢٥٦", "البقرة · الآيات ٢٥٥–٢٥٧"]);
});
