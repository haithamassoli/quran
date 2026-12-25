import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { getTranslations } from "next-intl/server";
import { JsonLd } from "@/components/json-ld";
import { SurahArticle } from "@/components/surah-article";
import { formatNumber } from "@/lib/format";
import { appBanner, openGraph } from "@/lib/metadata";
import { findSurahByParam, listSurahs } from "@/lib/quran";
import { absoluteUrl, surahPath } from "@/lib/site";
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
  const title = t("Surah.name", { name: surah.nameArabic });
  const description = t("SurahPage.metaDescription", {
    name: surah.nameArabic,
    number: formatNumber(surah.number),
    place: t(`Surah.revelation.${surah.revelationPlace}`),
    ayahs: formatNumber(surah.ayahCount),
  });
  const pathname = surahPath(surah.number);

  return {
    title,
    description,
    alternates: { canonical: pathname },
    openGraph: await openGraph({ title, description, url: pathname, card: pathname }),
    ...appBanner(pathname),
  };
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
      {/* The trail search results show above the title: the index, then this surah. */}
      <JsonLd
        data={{
          "@type": "BreadcrumbList",
          itemListElement: [
            { "@type": "ListItem", position: 1, name: t("Home.title"), item: absoluteUrl("/") },
            {
              "@type": "ListItem",
              position: 2,
              name: title,
              item: absoluteUrl(surahPath(surah.number)),
            },
          ],
        }}
      />
      <Reader key={surah.number} surah={surah.number}>
        <SurahArticle surah={surah} />
      </Reader>
    </>
  );
}
