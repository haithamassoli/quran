/**
 * Metadata that every page shares. Next.js merges the metadata of a layout and a page shallowly: a page that sets
 * `openGraph` replaces the layout's whole object, site name and locale included. So each page builds its own from
 * [openGraph] instead. It carries the share image too: the `opengraph-image` file convention would not reach a page
 * that sets `openGraph` itself. Imported, the image gets a hashed, immutable URL, and its alt text comes from the
 * catalogue. It shows the devices of the App Store header (docs/store), 1200 × 630.
 */
import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import shareImage from "@/assets/og-image.jpg";
import { pageHint } from "@/reader/page-hint";
import { formatNumber } from "./format";
import { APP_LINKS } from "./links";
import { type FoundLink, listSurahs } from "./quran";
import { surahPath } from "./site";

type OpenGraph = NonNullable<Metadata["openGraph"]>;

/**
 * Open Graph for a page: the site's fields with the page's [title], [description] and [url] (a pathname). [card] is
 * the path of a place in the mushaf, whose own picture it then shows (app/og/) instead of the site's.
 */
export async function openGraph({
  card,
  ...page
}: {
  title: string;
  description?: string;
  url: string;
  card?: string;
}): Promise<OpenGraph> {
  const t = await getTranslations("Site");
  return {
    type: "website",
    siteName: t("name"),
    // Open Graph wants language_TERRITORY; ar_AR is the generic Arabic its consumers (Facebook, WhatsApp) know.
    locale: "ar_AR",
    description: t("description"),
    images: [
      card
        ? { url: `/og${card}.jpg`, width: 1200, height: 630, type: "image/jpeg", alt: page.title }
        : {
            url: shareImage.src,
            width: shareImage.width,
            height: shareImage.height,
            type: "image/jpeg",
            alt: t("imageAlt"),
          },
    ],
    ...page,
  };
}

/**
 * The metadata of a page of text at [path], whose title and description are in its own messages. A page that people
 * search for has a longer [searched] title for the results, which a shared link does not need.
 */
export async function textPageMetadata(
  namespace: "About" | "DeleteAccount" | "GetApp" | "Privacy" | "SurahList",
  path: string,
  searched?: string,
): Promise<Metadata> {
  const t = await getTranslations(namespace);
  const [title, description] = [t("title"), t("description")];
  return {
    title: searched ?? title,
    description,
    alternates: { canonical: path },
    openGraph: await openGraph({ title, description, url: path }),
  };
}

/** Safari's banner on an iPhone: the page in the app, or the app in the store. The app reads the address it is given. */
const appBanner = (path: string): Pick<Metadata, "itunes"> => ({
  itunes: {
    appId: APP_LINKS.ios.replace(/.*\/id/, ""),
    appArgument: `${APP_LINKS.web}${path}`,
  },
});

/** The surah that is read first at the place of a link. */
export function surahOfLink({ address: { place }, surah }: FoundLink) {
  const number = place.kind === "surah" || place.kind === "ayahs" ? place.number : surah;
  const found = listSurahs()[number - 1];
  if (!found) throw new Error(`No surah ${number}`);
  return found;
}

/**
 * What a chat and a search engine are told of a surah, an ayah, a page, a juz or a hizb; nothing of an address outside
 * the mushaf. Its preview is its own: `og:url` is the link itself, as Facebook and WhatsApp read the preview from that
 * address. For a search engine it is a part of its surah's page (`canonical`), so that the thousands of ayahs do not
 * compete with the 114 surahs. The reader is told the page it opens on (reader/page-hint.ts).
 *
 * @param text the surah's own description, or the ayahs themselves, which become it when the server has its pack.
 */
export async function placeMetadata(link: FoundLink | undefined, text?: string): Promise<Metadata> {
  if (!link) return {};
  const t = await getTranslations();
  const { place } = link.address;
  const surah = surahOfLink(link);
  const name = t("Surah.name", { name: surah.nameArabic });
  const title =
    place.kind === "surah"
      ? name
      : place.kind === "ayahs"
        ? `${surah.nameArabic}: ${formatNumber(place.first)}${place.last === place.first ? "" : `-${formatNumber(place.last)}`}`
        : t(`PlacePage.${place.kind}`, { number: formatNumber(place.number) });
  const description =
    text ?? t("PlacePage.description", { title: place.kind === "ayahs" ? name : title, name });
  return {
    // The results show what the page of a surah has; a shared link and its card have the name alone.
    title: place.kind === "surah" ? t("SurahPage.metaTitle", { name: surah.nameArabic }) : title,
    description,
    alternates: { canonical: surahPath(surah.number) },
    openGraph: await openGraph({ title, description, url: link.path, card: link.path }),
    ...appBanner(link.path),
    other: { [pageHint]: `${link.path}=${link.page}` },
  };
}
