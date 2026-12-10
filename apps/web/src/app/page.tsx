import type { Metadata } from "next";
import { getLocale, getTranslations } from "next-intl/server";
import { SurahIndex } from "@/components/surah-index";
import { formatNumber } from "@/lib/format";
import { ayahCount, listSurahs, surahCount } from "@/lib/quran";
import { pageAlternates } from "@/lib/site";

export async function generateMetadata(): Promise<Metadata> {
  const locale = await getLocale();
  const t = await getTranslations("Home");

  return {
    title: t("title"),
    alternates: pageAlternates(locale),
  };
}

export default async function HomePage() {
  const locale = await getLocale();
  const t = await getTranslations("Home");

  return (
    <div className="mx-auto max-w-6xl px-4 sm:px-6 lg:px-8">
      <div className="pt-10 pb-8 sm:pt-14">
        <h1 className="font-naskh text-5xl leading-[1.4] font-bold sm:text-6xl sm:leading-[1.4]">
          {t("title")}
        </h1>
        <p className="mt-1 text-muted-foreground">
          {t("summary", {
            surahs: formatNumber(locale, surahCount),
            ayahs: formatNumber(locale, ayahCount),
          })}
        </p>
      </div>
      <SurahIndex surahs={listSurahs()} />
    </div>
  );
}
