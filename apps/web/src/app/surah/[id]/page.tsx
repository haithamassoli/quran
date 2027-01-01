import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { getTranslations } from "next-intl/server";
import { JsonLd } from "@/components/json-ld";
import { SurahArticle } from "@/components/surah-article";
import { formatNumber } from "@/lib/format";
import { placeMetadata } from "@/lib/metadata";
import { findLink, findSurahByParam, listSurahs } from "@/lib/quran";
import { absoluteUrl, surahPath } from "@/lib/site";
import { trailData } from "@/lib/structured-data";
import { openPack } from "@/reader/pack";
import { Reader } from "@/reader/reader";

type Props = PageProps<"/surah/[id]">;

/**
 * `params` is awaited outside <Suspense> on purpose. All 114 surahs are prerendered, so links
 * between them are served from static output; only a number outside the mushaf is rendered on
 * demand, and that request has to block so `notFound()` can answer with a 404 status.
 */
export const instant = false;

export function generateStaticParams() {
  return listSurahs().map((surah) => ({ id: String(surah.number) }));
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { id } = await params;
  const surah = findSurahByParam(id);
  if (!surah) {
    return {};
  }

  const t = await getTranslations();
  const description = t("SurahPage.metaDescription", {
    name: surah.nameArabic,
    number: formatNumber(surah.number),
    place: t(`Surah.revelation.${surah.revelationPlace}`),
    ayahs: formatNumber(surah.ayahCount),
  });
  return placeMetadata(findLink(surahPath(surah.number)), description);
}

export default async function SurahPage({ params }: Props) {
  const { id } = await params;
  const surah = findSurahByParam(id);
  if (!surah) {
    notFound();
  }

  const t = await getTranslations();
  const title = t("Surah.name", { name: surah.nameArabic });

  return (
    <>
      <JsonLd
        data={[
          await trailData(
            { name: t("SurahList.title"), path: "/surah" },
            { name: title, path: surahPath(surah.number) },
          ),
          {
            "@type": "Chapter",
            name: title,
            position: surah.number,
            url: absoluteUrl(surahPath(surah.number)),
            inLanguage: "ar",
            isPartOf: { "@type": "Book", name: t("SurahPage.book"), inLanguage: "ar" },
          },
        ]}
      />
      <Reader key={surah.number} surah={surah.number}>
        <SurahArticle
          surah={surah}
          ayahs={{ first: 1, last: surah.ayahCount }}
          goal={openPack()?.surahFacts()[surah.number - 1]?.goal}
        />
      </Reader>
    </>
  );
}
