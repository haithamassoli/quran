import Link from "next/link";
import { getTranslations } from "next-intl/server";
import { Logo } from "./logo";
import { ThemeSwitcher } from "./theme-switcher";

export async function SiteHeader() {
  const t = await getTranslations();

  return (
    <header className="border-b">
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <Link href="/" aria-label={t("Header.home")} className="-ms-1 rounded-md px-1 py-1">
          <Logo className="h-10" />
        </Link>
        <nav aria-label={t("Header.navigation")} className="flex items-center gap-1">
          <ThemeSwitcher />
        </nav>
      </div>
    </header>
  );
}
