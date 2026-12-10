import { env } from "@/env";

/** Absolute URL of a pathname ("/" or "/surah/2") of the site. */
export function absoluteUrl(pathname = "/"): string {
  return pathname === "/" ? env.NEXT_PUBLIC_SITE_URL : `${env.NEXT_PUBLIC_SITE_URL}${pathname}`;
}

/** Path of a surah page. */
export function surahPath(number: number): `/surah/${number}` {
  return `/surah/${number}`;
}
