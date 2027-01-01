import Link from "next/link";
import { getTranslations } from "next-intl/server";

const linkClass = "inline-flex min-h-8 items-center hover:text-foreground hover:underline";

/** The pages around the reader, for the foot of each page and for who meets the home page in words. */
export async function SiteLinks({ className = "" }: { className?: string }) {
  const t = await getTranslations();
  return (
    <nav
      aria-label={t("Site.footerLinks")}
      className={`flex flex-wrap gap-x-6 gap-y-1 ${className}`}
    >
      <Link href="/about" className={linkClass}>
        {t("About.title")}
      </Link>
      <Link href="/surah" className={linkClass}>
        {t("SurahList.title")}
      </Link>
      {/* Not a Link: its address sends a phone on to a store (next.config.ts), which only the browser can follow. */}
      <a href="/app" className={linkClass}>
        {t("GetApp.title")}
      </a>
      <Link href="/privacy" className={linkClass}>
        {t("Privacy.title")}
      </Link>
    </nav>
  );
}
