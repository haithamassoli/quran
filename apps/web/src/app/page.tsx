import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { JsonLd } from "@/components/json-ld";
import { SurahIndex } from "@/components/surah-index";
import { formatNumber } from "@/lib/format";
import { openGraph } from "@/lib/metadata";
import { ayahCount, listSurahs, surahCount } from "@/lib/quran";
import { absoluteUrl } from "@/lib/site";
import { ReaderBoot } from "@/reader/boot";
import { Reader } from "@/reader/reader";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations();

  return {
    title: t("Reader.title"),
    alternates: { canonical: "/" },
    openGraph: await openGraph({ title: t("Site.name"), url: "/" }),
  };
}

export default async function HomePage() {
  const t = await getTranslations();

  return (
    <>
      {/* The site as a whole, for search engines: its name in the results and the language of its pages. */}
      <JsonLd
        data={{
          "@type": "WebSite",
          name: t("Site.name"),
          url: absoluteUrl("/"),
          description: t("Site.description"),
          inLanguage: "ar",
        }}
      />
      <ReaderBoot />
      <Reader>
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          <div className="pt-10 pb-8 sm:pt-14">
            <h1 className="font-naskh text-5xl leading-[1.4] font-bold sm:text-6xl sm:leading-[1.4]">
              {t("Home.title")}
            </h1>
            <p className="mt-1 text-muted-foreground">
              {t("Home.summary", {
                surahs: formatNumber(surahCount),
                ayahs: formatNumber(ayahCount),
              })}
            </p>
          </div>
          <SurahIndex surahs={listSurahs()} />
        </div>
      </Reader>
    </>
  );
}
