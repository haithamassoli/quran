import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { HomeIntro } from "@/components/home-intro";
import { JsonLd } from "@/components/json-ld";
import { env } from "@/env";
import { formatNumber } from "@/lib/format";
import { openGraph } from "@/lib/metadata";
import { ayahCount, listSurahs, surahCount } from "@/lib/quran";
import { siteData } from "@/lib/structured-data";
import { openPack } from "@/reader/pack";
import { Reader, SurahIndexLater } from "@/reader/reader";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations();

  return {
    title: { absolute: t("Home.metaTitle") },
    alternates: { canonical: "/" },
    openGraph: await openGraph({ title: t("Site.name"), url: "/" }),
  };
}

export default async function HomePage() {
  // The reader shows the list of surahs only on a site without the pack. A build that bundles its pack serves that very
  // one, so it does not send a list nobody would see; any other server may run without the pack it was built beside.
  const packed = env.QURAN_PACK_BUNDLE === "1" && openPack();

  return (
    <>
      <JsonLd data={await siteData()} />
      <Reader index={!packed && <Index />}>
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          <HomeIntro />
        </div>
      </Reader>
    </>
  );
}

/** The surahs with a search over them, which the reader shows only on a site without the pack. */
async function Index() {
  const t = await getTranslations("Home");
  return (
    <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
      <h2 className="mt-10 text-2xl leading-[1.5] font-bold">{t("title")}</h2>
      <p className="mt-1 mb-8 text-muted-foreground">
        {t("summary", { surahs: formatNumber(surahCount), ayahs: formatNumber(ayahCount) })}
      </p>
      <SurahIndexLater surahs={listSurahs()} />
    </div>
  );
}
