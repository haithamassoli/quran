import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { SurahArticle } from "@/components/surah-article";
import { placeMetadata, surahOfLink } from "@/lib/metadata";
import { findLink } from "@/lib/quran";
import { Reader } from "@/reader/reader";

type Props = PageProps<"/page/[page]">;

// As on the surah pages: a number outside the mushaf has to block, to answer with a 404 status.
export const instant = false;

/** One, which Next.js asks for: the others are written as they are first asked for, not by every build. */
export function generateStaticParams() {
  return [{ page: "1" }];
}

const linkOf = async ({ params }: Props) => findLink(`/page/${(await params).page}`);

export async function generateMetadata(props: Props): Promise<Metadata> {
  const link = await linkOf(props);
  return link ? placeMetadata(link) : {};
}

/** A page of the mushaf by its number, which is also the address the reader keeps while it is read. */
export default async function Page(props: Props) {
  const link = await linkOf(props);
  if (!link) notFound();
  return (
    <Reader>
      <SurahArticle surah={surahOfLink(link)} />
    </Reader>
  );
}
