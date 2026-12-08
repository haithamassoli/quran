import { getTranslations } from "next-intl/server";
import { Suspense } from "react";
import { Link } from "@/i18n/navigation";
import { LocaleSwitcher, LocaleSwitcherFallback } from "./locale-switcher";
import { Star } from "./star";
import { ThemeSwitcher } from "./theme-switcher";

export async function SiteHeader() {
  const t = await getTranslations();

  return (
    <header className="border-b">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <Link
          href="/"
          aria-label={t("Header.home")}
          className="-ms-1 flex items-center gap-2.5 rounded-md px-1 py-1"
        >
          <Star className="size-7" />
          <span className="font-naskh text-2xl leading-none font-bold">{t("Site.name")}</span>
        </Link>
        <nav aria-label={t("Header.navigation")} className="flex items-center gap-1">
          <Suspense fallback={<LocaleSwitcherFallback />}>
            <LocaleSwitcher />
          </Suspense>
          <ThemeSwitcher />
        </nav>
      </div>
    </header>
  );
}
