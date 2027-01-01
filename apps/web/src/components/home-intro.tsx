import { getTranslations } from "next-intl/server";
import { SiteLinks } from "./site-links";

/** What the site is and where to go on, in words, for the home page, which is otherwise the mushaf alone. */
export async function HomeIntro() {
  const t = await getTranslations();
  return (
    <div className="pt-10 sm:pt-14">
      <h1 className="text-3xl leading-[1.5] font-bold text-balance sm:text-4xl sm:leading-[1.5]">
        {t("Home.heading")}
      </h1>
      <p className="mt-3 max-w-3xl leading-8 text-pretty text-muted-foreground">
        {t("About.lead")}
      </p>
      <SiteLinks className="mt-4" />
    </div>
  );
}
