import type { Metadata } from "next";
import { PlacePage } from "@/app/place-page";
import { env } from "@/env";
import { placeMetadata } from "@/lib/metadata";
import { findLink } from "@/lib/quran";

type Props = PageProps<"/page/[page]">;

// As on the surah pages: a number outside the mushaf has to block, to answer with a 404 status.
export const instant = false;

/**
 * All 604 in the build that is deployed, the one with a pack in it: the reader keeps this address while it is read, so
 * a tab opened again asks for it, and must not wait for a function to start. Another build writes the one that Next.js
 * asks for, and its server the others as they are first asked for.
 */
export function generateStaticParams() {
  const pages = env.QURAN_PACK_BUNDLE === "1" ? 604 : 1;
  return Array.from({ length: pages }, (_, index) => ({ page: String(index + 1) }));
}

const linkOf = async ({ params }: Props) => findLink(`/page/${(await params).page}`);

export async function generateMetadata(props: Props): Promise<Metadata> {
  return placeMetadata(await linkOf(props));
}

/** A page of the mushaf by its number, which is also the address the reader keeps while it is read. */
export default async function Page(props: Props) {
  return <PlacePage link={await linkOf(props)} />;
}
