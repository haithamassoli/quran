import type { Metadata } from "next";
import { PlacePage } from "@/app/place-page";
import { formatNumber } from "@/lib/format";
import { placeMetadata } from "@/lib/metadata";
import { findLink } from "@/lib/quran";
import { uthmaniAyahs } from "@/reader/ayah-texts";

type Props = PageProps<"/surah/[id]/[ayahs]">;

// As on the surah pages: an ayah outside the surah has to block, to answer with a 404 status.
export const instant = false;

/** One, which Next.js asks for: an ayah's page is written when its link is first opened. */
export function generateStaticParams() {
  return [{ id: "2", ayahs: "255" }];
}

async function linkOf({ params }: Props) {
  const { id, ayahs } = await params;
  return findLink(`/surah/${id}/${ayahs}`);
}

export async function generateMetadata(props: Props): Promise<Metadata> {
  const link = await linkOf(props);
  if (link?.address.place.kind !== "ayahs") return {};
  const { number, first, last } = link.address.place;
  const texts = uthmaniAyahs(number, first, last)?.map(({ ayah, text }) =>
    first === last ? text : `${text} (${formatNumber(ayah)})`,
  );
  // A long range is named rather than quoted: a preview shows a few lines.
  const quote =
    texts?.length && texts.join(" ").length <= 1200 ? `﴿${texts.join(" ")}﴾` : undefined;
  return placeMetadata(link, quote);
}

/** One ayah or a few of a surah, `/surah/2/255` or `/surah/2/255-257`: the mushaf open on them. */
export default async function AyahsPage(props: Props) {
  return <PlacePage link={await linkOf(props)} />;
}
