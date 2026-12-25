import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { SurahArticle } from "@/components/surah-article";
import { placeMetadata, surahOfLink } from "@/lib/metadata";
import { findLink } from "@/lib/quran";
import { Reader } from "@/reader/reader";

type Props = PageProps<"/hizb/[hizb]">;

// As on the surah pages: a number outside the mushaf has to block, to answer with a 404 status.
export const instant = false;

export function generateStaticParams() {
  return Array.from({ length: 60 }, (_, index) => ({ hizb: String(index + 1) }));
}

const linkOf = async ({ params }: Props) => findLink(`/hizb/${(await params).hizb}`);

export async function generateMetadata(props: Props): Promise<Metadata> {
  const link = await linkOf(props);
  return link ? placeMetadata(link) : {};
}

/** The mushaf open where a hizb begins. */
export default async function Page(props: Props) {
  const link = await linkOf(props);
  if (!link) notFound();
  return (
    <Reader>
      <SurahArticle surah={surahOfLink(link)} />
    </Reader>
  );
}
