import { notFound } from "next/navigation";
import { SurahArticle } from "@/components/surah-article";
import { surahOfLink } from "@/lib/metadata";
import type { FoundLink } from "@/lib/quran";
import { Reader } from "@/reader/reader";

/** The mushaf open at the place of a link, for the pages of an ayah, a page, a juz and a hizb; a 404 without one. */
export function PlacePage({ link }: { link: FoundLink | undefined }) {
  if (!link) notFound();
  const { place } = link.address;
  return (
    <Reader>
      <SurahArticle surah={surahOfLink(link)} ayahs={place.kind === "ayahs" ? place : undefined} />
    </Reader>
  );
}
