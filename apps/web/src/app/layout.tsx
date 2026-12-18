import type { Metadata, Viewport } from "next";
import { NextIntlClientProvider } from "next-intl";
import { getTranslations } from "next-intl/server";
import { ServiceWorker } from "@/components/service-worker";
import { SiteHeader } from "@/components/site-header";
import { ThemeProvider } from "@/components/theme-provider";
import { env } from "@/env";
import { fontVariables } from "@/lib/fonts";
import "./globals.css";

/**
 * Every route must be completely prerendered: nothing on this site depends on the request.
 * It also means a path that was not generated at build time (an unknown surah number, a mistyped
 * URL) is rendered in full before the response starts, so `notFound()` still produces a real 404
 * status instead of a streamed "soft 404".
 */
export const ensureStatic = "navigation";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Site");
  const name = t("name");

  return {
    metadataBase: new URL(env.NEXT_PUBLIC_SITE_URL),
    title: { default: name, template: `%s | ${name}` },
    description: t("description"),
    applicationName: name,
    openGraph: { type: "website", siteName: name, locale: "ar" },
    formatDetection: { telephone: false },
  };
}

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#fff9f2" },
    { media: "(prefers-color-scheme: dark)", color: "#19191b" },
  ],
};

export default async function RootLayout({ children }: LayoutProps<"/">) {
  const t = await getTranslations("Site");

  return (
    <html
      lang="ar"
      dir="rtl"
      className={fontVariables}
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
        <ServiceWorker />
      </body>
    </html>
  );
}
