import { getTranslations } from "next-intl/server";
import {
  bookShelves,
  featureNames,
  aboutFigures as figures,
  platforms,
  questionNames,
} from "@/lib/about";
import { APP_LINKS } from "@/lib/links";
import { listSurahs } from "@/lib/quran";
import { absoluteUrl, surahPath } from "@/lib/site";

/**
 * The site in one Markdown text for assistants that read a page rather than run it (llmstxt.org): the words of
 * `/about`, and the address of each surah.
 */
export async function GET() {
  const t = await getTranslations();
  const link = (name: string, url: string) => `- [${name}](${url})`;

  const text = [
    `# ${t("Site.name")}`,
    `> ${t("About.lead")}`,
    `## ${t("Site.footerLinks")}`,
    [
      link(t("About.title"), absoluteUrl("/about")),
      link(t("SurahList.title"), absoluteUrl("/surah")),
      link(t("GetApp.title"), absoluteUrl("/app")),
      link(t("GetApp.appStore"), APP_LINKS.ios),
      link(t("GetApp.googlePlay"), APP_LINKS.android),
      link(t("Privacy.title"), absoluteUrl("/privacy")),
    ].join("\n"),
    `## ${t("About.features")}`,
    ...featureNames.flatMap((name) => [
      `### ${t(`About.feature.${name}.title`)}`,
      t(`About.feature.${name}.body`, figures),
      t(`About.feature.${name}.points`, figures).replace(/^/gm, "- "),
    ]),
    `## ${t("About.shelves")}`,
    t("About.shelvesBody"),
    bookShelves()
      .map(({ category, names }) => {
        const books = names.map((name) => t(name)).join("، ");
        return `- ${t(`Study.category.${category}`)}: ${books}`;
      })
      .join("\n"),
    `## ${t("About.platforms")}`,
    [
      [t("About.platform.feature"), t("About.platform.phones"), t("About.platform.web")],
      ["---", "---", "---"],
      ...platforms.map(({ row, phones, web }) => [
        t(`About.row.${row}`),
        t(`About.${phones}`),
        t(`About.${web}`),
      ]),
    ]
      .map((cells) => `| ${cells.join(" | ")} |`)
      .join("\n"),
    `## ${t("About.faq")}`,
    ...questionNames.flatMap((name) => [
      `### ${t(`About.question.${name}.q`)}`,
      t(`About.question.${name}.a`, figures),
    ]),
    `## ${t("Home.title")}`,
    listSurahs()
      .map(({ number, nameArabic }) =>
        link(t("Surah.name", { name: nameArabic }), absoluteUrl(surahPath(number))),
      )
      .join("\n"),
  ].join("\n\n");

  return new Response(`${text}\n`, { headers: { "Content-Type": "text/plain; charset=utf-8" } });
}
