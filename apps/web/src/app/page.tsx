import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { SurahIndex } from "@/components/surah-index";
import { formatNumber } from "@/lib/format";
import { ayahCount, listSurahs, surahCount } from "@/lib/quran";
import { ReaderBoot } from "@/reader/boot";
import { Reader } from "@/reader/reader";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Reader");

  return {
    title: t("title"),
    alternates: { canonical: "/" },
  };
}

export default async function HomePage() {
  const t = await getTranslations("Home");

  return (
    <>
      <ReaderBoot />
      <Reader>
        <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
          <div className="pt-10 pb-8 sm:pt-14">
            <h1 className="font-naskh text-5xl leading-[1.4] font-bold sm:text-6xl sm:leading-[1.4]">
              {t("title")}
            </h1>
            <p className="mt-1 text-muted-foreground">
              {t("summary", {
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
