import type { Metadata, Viewport } from "next";
import { NextIntlClientProvider } from "next-intl";
import { getMessages, getTranslations } from "next-intl/server";
import { FocusModality } from "@/components/focus-modality";
import { ServiceWorker } from "@/components/service-worker";
import { SiteHeader } from "@/components/site-header";
import { SiteLinks } from "@/components/site-links";
import { ThemeProvider } from "@/components/theme-provider";
import { env } from "@/env";
import { pickFirst } from "@/i18n/first";
import { fontVariables } from "@/lib/fonts";
import { openGraph } from "@/lib/metadata";
import { ReaderBoot } from "@/reader/boot";
import { OrnamentsBoot } from "@/reader/ornaments/boot";
import { ReaderRecover } from "@/reader/recover";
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
    // Pages without metadata of their own (not found, offline) still share as the site. Pages that set `openGraph`
    // build it from the same helper, since theirs replaces this one whole.
    openGraph: await openGraph({ title: name, url: "/" }),
    // X reads the title, description and image from Open Graph; it only needs to be told to show the image large.
    twitter: { card: "summary_large_image" },
    // An iPhone or iPad home screen: the short name under the icon, and a status bar in the page's colour.
    appleWebApp: { title: name, statusBarStyle: "default" },
    // Indexing stays the default; this only lets Google show the large share image and whole snippets.
    robots: { googleBot: { "max-image-preview": "large", "max-snippet": -1 } },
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
      <head>
        <ReaderRecover />
        <ReaderBoot />
        {/* After the reader's: a classic script waits for the stylesheets above it, and the parser waits with it. */}
        <OrnamentsBoot />
      </head>
      <body className="flex flex-col">
        <NextIntlClientProvider messages={pickFirst(await getMessages())}>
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
              <div className="mx-auto max-w-6xl px-4 py-8 text-sm text-muted-foreground sm:px-6 lg:px-8">
                <p>{t("footer")}</p>
                <SiteLinks className="mt-3" />
              </div>
            </footer>
          </ThemeProvider>
        </NextIntlClientProvider>
        <ServiceWorker />
        <FocusModality />
      </body>
    </html>
  );
}
