/**
 * Metadata that every page shares. Next.js merges the metadata of a layout and a page shallowly: a page that sets
 * `openGraph` replaces the layout's whole object, site name and locale included. So each page builds its own from
 * [openGraph] instead. It carries the share image too: the `opengraph-image` file convention would not reach a page
 * that sets `openGraph` itself. Imported, the image gets a hashed, immutable URL, and its alt text comes from the
 * catalogue. The design is the "Ay wa Bayan OG image" canvas, 1200 × 630.
 */
import type { Metadata } from "next";
import { getTranslations } from "next-intl/server";
import shareImage from "@/assets/og-image.jpg";

type OpenGraph = NonNullable<Metadata["openGraph"]>;

/** Open Graph for a page: the site's fields with the page's [title], [description] and [url] (a pathname). */
export async function openGraph(page: {
  title: string;
  description?: string;
  url: string;
}): Promise<OpenGraph> {
  const t = await getTranslations("Site");
  return {
    type: "website",
    siteName: t("name"),
    // Open Graph wants language_TERRITORY; ar_AR is the generic Arabic its consumers (Facebook, WhatsApp) know.
    locale: "ar_AR",
    description: t("description"),
    images: [
      {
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
