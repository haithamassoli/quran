"use client";

import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import { type AbstractIntlMessages, NextIntlClientProvider, useTranslations } from "next-intl";
import { Suspense, use, useEffect } from "react";
import { StatusPage } from "@/components/status-page";
import { ThemeProvider } from "@/components/theme-provider";
import { fontVariables } from "@/lib/fonts";
import { formatNumber } from "@/lib/format";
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
  const t = useTranslations("ServerError");

  return (
    <>
      <title>{t("title")}</title>
      <StatusPage
        mark={formatNumber(500)}
        title={t("title")}
        actions={
          <>
            <button
              type="button"
              className={buttonVariants({ size: "lg", className: "px-4" })}
              onClick={() => retry()}
            >
              {t("retry")}
            </button>
            <a
              href="/"
              className={buttonVariants({ size: "lg", variant: "outline", className: "px-4" })}
            >
              {t("back")}
            </a>
          </>
        }
      >
        <p>{t("body")}</p>
      </StatusPage>
    </>
  );
}
