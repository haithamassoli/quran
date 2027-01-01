/**
 * What the pages say of themselves in schema.org's terms (components/json-ld.tsx). The site, its publisher and the
 * app are each described once and named by their `@id` elsewhere, so that an engine takes them for one thing.
 *
 * Nothing here may say what the page itself does not show, and no rating belongs here until the stores have one to
 * quote.
 */
import { getTranslations } from "next-intl/server";
import { aboutFigures, featureNames, questionNames } from "./about";
import { APP_LINKS } from "./links";
import { absoluteUrl } from "./site";

const ids = {
  site: () => absoluteUrl("/#website"),
  publisher: () => absoluteUrl("/#publisher"),
  app: () => absoluteUrl("/#app"),
};

/** The site and who publishes it, for the home page. */
export async function siteData() {
  const t = await getTranslations("Site");
  return [
    {
      "@type": "WebSite",
      "@id": ids.site(),
      name: t("name"),
      alternateName: ["Ay wa Bayan", "آي وبيان: القرآن الكريم"],
      url: absoluteUrl("/"),
      description: t("description"),
      inLanguage: "ar",
      publisher: { "@id": ids.publisher() },
    },
    {
      "@type": "Organization",
      "@id": ids.publisher(),
      name: t("name"),
      url: absoluteUrl("/"),
      logo: absoluteUrl("/icons/icon-512.png"),
      sameAs: [APP_LINKS.ios, APP_LINKS.android],
    },
  ];
}

/** The app itself, free on every platform it runs on. */
export async function appData() {
  const t = await getTranslations();
  return {
    "@type": ["MobileApplication", "WebApplication"],
    "@id": ids.app(),
    name: t("Site.name"),
    alternateName: "Ay wa Bayan",
    url: absoluteUrl("/about"),
    description: t("About.description"),
    inLanguage: "ar",
    applicationCategory: "EducationalApplication",
    operatingSystem: "iOS, iPadOS, Android, Web",
    browserRequirements: "Requires JavaScript",
    installUrl: [APP_LINKS.ios, APP_LINKS.android],
    image: absoluteUrl("/icons/icon-512.png"),
    isAccessibleForFree: true,
    offers: { "@type": "Offer", price: 0, priceCurrency: "USD" },
    featureList: featureNames.map((name) => t(`About.feature.${name}.title`)),
    publisher: { "@id": ids.publisher() },
  };
}

/** The questions of «أسئلة شائعة», as the page answers them. */
export async function questionsData() {
  const t = await getTranslations("About.question");
  return {
    "@type": "FAQPage",
    mainEntity: questionNames.map((name) => ({
      "@type": "Question",
      name: t(`${name}.q`),
      acceptedAnswer: { "@type": "Answer", text: t(`${name}.a`, aboutFigures()) },
    })),
  };
}

/** The trail that search results show above a title: the [steps] from the home page to this one. */
export async function trailData(...steps: { name: string; path: string }[]) {
  const t = await getTranslations("Site");
  return {
    "@type": "BreadcrumbList",
    itemListElement: [{ name: t("name"), path: "/" }, ...steps].map(({ name, path }, index) => ({
      "@type": "ListItem",
      position: index + 1,
      name,
      item: absoluteUrl(path),
    })),
  };
}
