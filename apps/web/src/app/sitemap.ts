import type { MetadataRoute } from "next";
import { routing } from "@/i18n/routing";
import { listSurahs } from "@/lib/quran";
import { languageAlternates, localizedUrl, surahPath } from "@/lib/site";

export default function sitemap(): MetadataRoute.Sitemap {
  const pathnames = ["/", ...listSurahs().map((surah) => surahPath(surah.number))];

  return pathnames.flatMap((pathname) =>
    routing.locales.map((locale) => ({
      url: localizedUrl(locale, pathname),
      changeFrequency: "monthly" as const,
      priority: pathname === "/" ? 1 : 0.8,
      alternates: { languages: languageAlternates(pathname) },
    })),
  );
}
