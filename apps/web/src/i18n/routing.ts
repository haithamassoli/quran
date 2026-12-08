import { defineRouting } from "next-intl/routing";

export const routing = defineRouting({
  locales: ["ar", "en"],
  defaultLocale: "ar",
  localePrefix: "always",
  // hreflang alternates are emitted per page by generateMetadata (see lib/site.ts).
  alternateLinks: false,
});

export type Locale = (typeof routing.locales)[number];

const RTL_LOCALES: ReadonlySet<Locale> = new Set(["ar"]);

export function directionOf(locale: Locale): "rtl" | "ltr" {
  return RTL_LOCALES.has(locale) ? "rtl" : "ltr";
}
