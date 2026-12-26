import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import type { ReactNode } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { StatusPage } from "./status-page";

/**
 * What both error boundaries (error.tsx and global-error.tsx) show, with what only one of them knows ([children])
 * under the text. Apart from [StatusPage], which stays free of next-intl.
 */
export function ServerError({ retry, children }: { retry: () => void; children?: ReactNode }) {
  const t = useFirstTranslations("ServerError");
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
      {children}
    </StatusPage>
  );
}
