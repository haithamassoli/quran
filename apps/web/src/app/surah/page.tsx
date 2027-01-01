import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { JsonLd } from "@/components/json-ld";
import { SurahRow } from "@/components/surah-row";
import { formatNumber } from "@/lib/format";
import { textPageMetadata } from "@/lib/metadata";
import { ayahCount, listSurahs, surahCount } from "@/lib/quran";
import { trailData } from "@/lib/structured-data";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("SurahList");
  return textPageMetadata("SurahList", "/surah", t("metaTitle"));
}

/**
 * The 114 surahs as plain links. The reader has an index of its own; this one is for whoever arrives from a search,
 * and the way by which a crawler finds every surah, since the home page is the mushaf and lists none.
 */
export default async function SurahListPage() {
  const t = await getTranslations();
  const surahs = listSurahs();
  const makkah = surahs.filter(({ revelationPlace }) => revelationPlace === "makkah").length;

  return (
    <div className="mx-auto max-w-6xl px-4 pt-10 sm:px-6 sm:pt-14 lg:px-8">
      <JsonLd data={await trailData({ name: t("SurahList.title"), path: "/surah" })} />
      <h1 className="text-3xl leading-[1.5] font-bold text-balance sm:text-4xl sm:leading-[1.5]">
        {t("SurahList.title")}
      </h1>
      <p className="mt-2 max-w-3xl leading-8 text-pretty text-muted-foreground">
        {t("SurahList.intro", {
          surahs: formatNumber(surahCount),
          ayahs: formatNumber(ayahCount),
          makkah: formatNumber(makkah),
          madinah: formatNumber(surahCount - makkah),
        })}
      </p>
      <ol
        aria-label={t("Home.listLabel")}
        className="mt-8 grid gap-x-10 border-t sm:grid-cols-2 xl:grid-cols-3"
      >
        {surahs.map((surah) => (
          <li key={surah.number} className="border-b">
            <SurahRow surah={surah} />
          </li>
        ))}
      </ol>
    </div>
  );
}
