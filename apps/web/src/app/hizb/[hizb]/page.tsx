import type { Metadata } from "next";
import { PlacePage } from "@/app/place-page";
import { placeMetadata } from "@/lib/metadata";
import { findLink } from "@/lib/quran";

type Props = PageProps<"/hizb/[hizb]">;

// As on the surah pages: a number outside the mushaf has to block, to answer with a 404 status.
export const instant = false;

export function generateStaticParams() {
  return Array.from({ length: 60 }, (_, index) => ({ hizb: String(index + 1) }));
}

const linkOf = async ({ params }: Props) => findLink(`/hizb/${(await params).hizb}`);

export async function generateMetadata(props: Props): Promise<Metadata> {
  return placeMetadata(await linkOf(props));
}

/** The mushaf open where a hizb begins. */
export default async function Page(props: Props) {
  return <PlacePage link={await linkOf(props)} />;
}
