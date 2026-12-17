/**
 * Paths and links the browser uses. They read no environment variable, so client components import them from
 * here rather than from site.ts, whose `env` brings the Zod schema of env.ts into the page's JavaScript.
 */

/** Path of a surah page. */
export function surahPath(number: number): `/surah/${number}` {
  return `/surah/${number}`;
}

/**
 * Where Ay wa Bayan can be had, for «شارك التطبيق». The site is the public one, not this deployment's
 * `NEXT_PUBLIC_SITE_URL`, so a preview or a local server never shares its own address. The App Store link names
 * no storefront, so Apple opens the store of whoever taps it. The native app keeps the same links in
 * `shared/ui/.../settings/AppLinks.kt`.
 */
export const APP_LINKS = {
  web: "https://quran.assoli.site",
  ios: "https://apps.apple.com/app/id6846642919",
  android: "https://play.google.com/store/apps/details?id=com.haithamassoli.aywabayan",
} as const;
