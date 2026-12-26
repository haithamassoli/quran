import type { Metadata } from "next";
import { PlacePage } from "@/app/place-page";
import { placeMetadata } from "@/lib/metadata";
import { findLink } from "@/lib/quran";

type Props = PageProps<"/page/[page]">;

// As on the surah pages: a number outside the mushaf has to block, to answer with a 404 status.
export const instant = false;

/** One, which Next.js asks for: the others are written as they are first asked for, not by every build. */
export function generateStaticParams() {
  return [{ page: "1" }];
}

const linkOf = async ({ params }: Props) => findLink(`/page/${(await params).page}`);

export async function generateMetadata(props: Props): Promise<Metadata> {
  return placeMetadata(await linkOf(props));
}

/** A page of the mushaf by its number, which is also the address the reader keeps while it is read. */
export default async function Page(props: Props) {
  return <PlacePage link={await linkOf(props)} />;
}
