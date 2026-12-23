/**
 * Absolute URLs of the site, from the validated `NEXT_PUBLIC_SITE_URL` (env.ts), for the server: metadata and the
 * sitemap. Client components import their paths from links.ts, which does not bring env.ts's Zod schema with it.
 */
import { env } from "@/env";

// The server's pages keep importing their paths from here.
export { surahPath } from "./links";

/** Absolute URL of a pathname ("/" or "/surah/2") of the site. */
export function absoluteUrl(pathname: string): string {
  return pathname === "/" ? env.NEXT_PUBLIC_SITE_URL : `${env.NEXT_PUBLIC_SITE_URL}${pathname}`;
}
