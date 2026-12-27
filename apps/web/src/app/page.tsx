import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { JsonLd } from "@/components/json-ld";
import { SurahIndexLater } from "@/components/surah-index-later";
import { env } from "@/env";
import { formatNumber } from "@/lib/format";
import { openGraph } from "@/lib/metadata";
import { ayahCount, listSurahs, surahCount } from "@/lib/quran";
import { absoluteUrl } from "@/lib/site";
import { openPack } from "@/reader/pack";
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
  // The reader shows the list of surahs only on a site without the pack. A build that bundles its pack serves that very
  // one, so it does not send a list nobody would see; any other server may run without the pack it was built beside.
  const packed = env.QURAN_PACK_BUNDLE === "1" && openPack();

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
      <Reader>
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          <div className="pt-10 pb-8 sm:pt-14">
            <h1 className="text-4xl leading-[1.4] font-bold sm:text-5xl sm:leading-[1.4]">
              {t("Home.title")}
            </h1>
            <p className="mt-1 text-muted-foreground">
              {t("Home.summary", {
                surahs: formatNumber(surahCount),
                ayahs: formatNumber(ayahCount),
              })}
            </p>
          </div>
          {!packed && <SurahIndexLater surahs={listSurahs()} />}
        </div>
      </Reader>
    </>
  );
}
