import type { MetadataRoute } from "next";
import { server } from "@/account/present";
import { listSurahs } from "@/lib/quran";
import { absoluteUrl, surahPath } from "@/lib/site";

export default function sitemap(): MetadataRoute.Sitemap {
  const pathnames = ["/", ...listSurahs().map((surah) => surahPath(surah.number)), "/privacy"];
  // Without a server of accounts it answers 404.
  if (server) pathnames.push("/account/delete");

  return pathnames.map((pathname) => ({
    url: absoluteUrl(pathname),
    changeFrequency: "monthly" as const,
    priority: pathname === "/" ? 1 : 0.8,
  }));
}
