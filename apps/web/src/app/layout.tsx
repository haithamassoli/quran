import type { Metadata, Viewport } from "next";
import { Amiri, IBM_Plex_Sans_Arabic } from "next/font/google";
import { NextIntlClientProvider } from "next-intl";
import { getLocale, getTranslations } from "next-intl/server";
import { SiteHeader } from "@/components/site-header";
import { ThemeProvider } from "@/components/theme-provider";
import { env } from "@/env";
import { directionOf, routing } from "@/i18n/routing";
import "../globals.css";

/*
 * Both faces are under the SIL Open Font License.
 * Amiri: a revival of the Bulaq Press naskh, used for surah names and headings.
 * IBM Plex Sans Arabic: the interface face; one design covers Arabic and Latin.
 */
const naskh = Amiri({
  variable: "--font-naskh-face",
  subsets: ["arabic", "latin"],
  weight: ["400", "700"],
  display: "swap",
});

const ui = IBM_Plex_Sans_Arabic({
  variable: "--font-ui",
  subsets: ["arabic", "latin"],
  weight: ["400", "500", "600"],
  display: "swap",
});

/**
 * Every route must be completely prerendered: nothing on this site depends on the request.
 * It also means a path that was not generated at build time (an unknown surah number, a mistyped
 * URL) is rendered in full before the response starts, so `notFound()` still produces a real 404
 * status instead of a streamed "soft 404".
 */
export const ensureStatic = "navigation";

export function generateStaticParams() {
  return routing.locales.map((locale) => ({ locale }));
}

export async function generateMetadata(): Promise<Metadata> {
  const locale = await getLocale();
  const t = await getTranslations("Site");
  const name = t("name");

  return {
    metadataBase: new URL(env.NEXT_PUBLIC_SITE_URL),
    title: { default: name, template: `%s | ${name}` },
    description: t("description"),
    applicationName: name,
    openGraph: { type: "website", siteName: name, locale },
    formatDetection: { telephone: false },
  };
}

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#f7f9f6" },
    { media: "(prefers-color-scheme: dark)", color: "#0e1513" },
  ],
};

export default async function LocaleLayout({ children }: LayoutProps<"/[locale]">) {
  const locale = await getLocale();
  const t = await getTranslations("Site");

  return (
    <html
      lang={locale}
      dir={directionOf(locale)}
      className={`${ui.variable} ${naskh.variable}`}
      // next-themes sets data-theme on <html> before hydration.
      suppressHydrationWarning
    >
      <body className="flex flex-col">
        <NextIntlClientProvider>
          <ThemeProvider>
            <a
              href="#content"
              className="sr-only rounded-md bg-primary px-4 py-2 text-primary-foreground focus:not-sr-only focus:absolute focus:start-4 focus:top-4 focus:z-50"
            >
              {t("skipToContent")}
            </a>
            <SiteHeader />
            <main id="content" className="flex-1">
              {children}
            </main>
            <footer className="mt-16 border-t">
              <p className="mx-auto max-w-6xl px-4 py-8 text-sm text-muted-foreground sm:px-6 lg:px-8">
                {t("footer")}
              </p>
            </footer>
          </ThemeProvider>
        </NextIntlClientProvider>
      </body>
    </html>
  );
}
