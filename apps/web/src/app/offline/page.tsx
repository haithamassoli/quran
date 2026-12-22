import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import { WifiOff } from "lucide-react";
import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import { StatusPage } from "@/components/status-page";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("Offline");
  return { title: t("title"), robots: { index: false, follow: false } };
}

/**
 * What the service worker (public/sw.js) answers a page it cannot fetch without a connection, when the reader is
 * not downloaded. It is shown at the address that failed, often without its scripts, so it must work as plain
 * HTML: «أعد المحاولة» is a link to the same address (`href=""`), not a button that needs JavaScript.
 */
export default async function OfflinePage() {
  const t = await getTranslations("Offline");

  return (
    <StatusPage
      mark={<WifiOff aria-hidden="true" className="size-9 sm:size-10" />}
      title={t("title")}
      actions={
        // biome-ignore lint/a11y/useValidAnchor: an empty href is the address shown, which is what a retry loads.
        <a href="" className={buttonVariants({ size: "lg", className: "px-4" })}>
          {t("retry")}
        </a>
      }
    >
      <p>{t("body")}</p>
      <p className="text-sm">{t("hint")}</p>
    </StatusPage>
  );
}
