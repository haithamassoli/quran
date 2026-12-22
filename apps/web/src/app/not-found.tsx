import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import type { Metadata } from "next";
import Link from "next/link";
import { getTranslations } from "next-intl/server";
import { StatusPage } from "@/components/status-page";
import { formatNumber } from "@/lib/format";

export async function generateMetadata(): Promise<Metadata> {
  const t = await getTranslations("NotFound");
  // Next.js adds `noindex` to every 404 response itself.
  return { title: t("title") };
}

export default async function NotFound() {
  const t = await getTranslations("NotFound");

  return (
    <StatusPage
      mark={formatNumber(404)}
      title={t("title")}
      actions={
        <Link href="/" className={buttonVariants({ size: "lg", className: "px-4" })}>
          {t("back")}
        </Link>
      }
    >
      <p>{t("body")}</p>
    </StatusPage>
  );
}
