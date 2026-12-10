"use client";

import { buttonVariants } from "@aywabayan/ui/components/button";
import { useLocale, useTranslations } from "next-intl";
import { Link, usePathname } from "@/i18n/navigation";
import type { Locale } from "@/i18n/routing";

const OTHER_LOCALE: Record<Locale, Locale> = { ar: "en", en: "ar" };

/** Links to the page being viewed in the other language. */
export function LocaleSwitcher() {
  const pathname = usePathname();
  return <LocaleLink pathname={pathname} />;
}

/** Shown while the current pathname is not known yet: links to the other language's index. */
export function LocaleSwitcherFallback() {
  return <LocaleLink pathname="/" />;
}

function LocaleLink({ pathname }: { pathname: string }) {
  const t = useTranslations("Header");
  const target = OTHER_LOCALE[useLocale()];

  return (
    <Link
      // The pathname comes from the router, so it is a valid route of this app.
      href={pathname as "/"}
      locale={target}
      lang={target}
      hrefLang={target}
      aria-label={t("switchLocaleLabel")}
      className={buttonVariants({ variant: "ghost", size: "lg", className: "px-3" })}
    >
      {t("switchLocale")}
    </Link>
  );
}
