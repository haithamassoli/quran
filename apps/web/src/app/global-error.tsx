"use client";

import { type AbstractIntlMessages, NextIntlClientProvider } from "next-intl";
import { Suspense, use, useEffect } from "react";
import { ServerError } from "@/components/server-error";
import { ThemeProvider } from "@/components/theme-provider";
import { useFirstTranslations } from "@/i18n/use-first";
import { fontVariables } from "@/lib/fonts";
import { OrnamentsBoot } from "@/reader/ornaments/boot";
import "./globals.css";

/**
 * The root layout itself failed, so this renders the whole document in its place: without the root layout's
 * providers it brings its own messages, faces and theme. The link back is a full load for the same reason.
 *
 * Next.js loads this file's chunk with every page, so the messages are imported only when the page is shown: a
 * static import put the whole catalogue (40 KB) in that chunk.
 */
export default function GlobalError({ error, retry }: { error: unknown; retry: () => void }) {
  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <html lang="ar" dir="rtl" className={fontVariables} suppressHydrationWarning>
      <head>
        <OrnamentsBoot />
      </head>
      <body className="flex flex-col">
        <ThemeProvider>
          <main className="flex-1">
            <Suspense>
              <Localized retry={retry} />
            </Suspense>
          </main>
        </ThemeProvider>
      </body>
    </html>
  );
}

let messages: Promise<AbstractIntlMessages> | undefined;

function Localized({ retry }: { retry: () => void }) {
  // A failed import (no connection) leaves the keys in place of the text, rather than a blank document.
  messages ??= import("../../messages/ar.json").then(
    ({ default: all }) => ({ ServerError: all.ServerError }),
    () => ({}),
  );
  return (
    <NextIntlClientProvider locale="ar" messages={use(messages)} timeZone="UTC">
      <Content retry={retry} />
    </NextIntlClientProvider>
  );
}

function Content({ retry }: { retry: () => void }) {
  const t = useFirstTranslations("ServerError");

  return (
    <>
      <title>{t("title")}</title>
      <ServerError retry={retry} />
    </>
  );
}
