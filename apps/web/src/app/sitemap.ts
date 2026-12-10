import type { MetadataRoute } from "next";
import { listSurahs } from "@/lib/quran";
import { absoluteUrl, surahPath } from "@/lib/site";

export default function sitemap(): MetadataRoute.Sitemap {
  const pathnames = ["/", ...listSurahs().map((surah) => surahPath(surah.number))];

  return pathnames.map((pathname) => ({
    url: absoluteUrl(pathname),
    changeFrequency: "monthly" as const,
    priority: pathname === "/" ? 1 : 0.8,
  }));
}
