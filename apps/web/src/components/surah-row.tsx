import Link from "next/link";
import { useTranslations } from "next-intl";
import { counted, formatNumber } from "@/lib/format";
import { surahPath } from "@/lib/links";
import type { Surah } from "@/lib/quran";
import { Star } from "./star";

/** A surah in a list of them, on the server's page (app/surah) and in the one with a search (surah-index.tsx). */
export function SurahRow({ surah }: { surah: Surah }) {
  const t = useTranslations("Surah");
  const ayahs = t("ayahs", counted(surah.ayahCount));
  const revelation = t(`revelation.${surah.revelationPlace}`);

  return (
    <Link
      href={surahPath(surah.number)}
      className="group -mx-2 flex items-center gap-4 rounded-md px-2 py-3 transition-colors hover:bg-muted"
    >
      <Star className="transition-colors group-hover:text-primary">
        {formatNumber(surah.number)}
      </Star>
      <span className="min-w-0 flex-1">
        <span className="block text-xl leading-[1.5] font-medium">{surah.nameArabic}</span>
        <span className="block text-sm text-muted-foreground">{revelation}</span>
      </span>
      <span className="shrink-0 text-sm text-muted-foreground">{ayahs}</span>
    </Link>
  );
}
