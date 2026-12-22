"use client";

import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import { useTranslations } from "next-intl";
import { useEffect } from "react";
import { StatusPage } from "@/components/status-page";
import { formatNumber } from "@/lib/format";

/**
 * A page that failed to render below the root layout: the header and footer stay, and «أعد المحاولة» fetches and
 * renders the segment again. A server error reaches here as a generic message with a digest, which is shown so a
 * report can be matched with the server's log; its message never is, as it may carry internals.
 */
export default function ErrorPage({ error, retry }: { error: unknown; retry: () => void }) {
  const t = useTranslations("ServerError");
  const digest = error instanceof Error && "digest" in error ? String(error.digest) : undefined;

  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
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
          {/* A full load, not a client navigation: the router state may be what failed. */}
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
      {digest ? (
        <p className="text-sm">
          {t.rich("reference", {
            digest,
            code: (chunks) => (
              <code dir="ltr" className="font-mono">
                {chunks}
              </code>
            ),
          })}
        </p>
      ) : undefined}
    </StatusPage>
  );
}
