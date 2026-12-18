import { ChevronLeft, ChevronRight } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { getTranslations } from "next-intl/server";
import { JsonLd } from "@/components/json-ld";
import { Star } from "@/components/star";
import { formatNumber } from "@/lib/format";
import { openGraph } from "@/lib/metadata";
import { adjacentSurahs, findSurahByParam, listSurahs, type Surah } from "@/lib/quran";
import { absoluteUrl, surahPath } from "@/lib/site";
import { ReaderBoot } from "@/reader/boot";
import { Reader } from "@/reader/reader";

type Props = PageProps<"/surah/[id]">;

/**
 * `params` is awaited outside <Suspense> on purpose. All 114 surahs are prerendered, so links
 * between them are served from static output; only a number outside the mushaf is rendered on
 * demand, and that request has to block so `notFound()` can answer with a 404 status.
 */
export const instant = false;

export function generateStaticParams() {
  return listSurahs().map((surah) => ({ id: String(surah.number) }));
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { id } = await params;
  const surah = findSurahByParam(id);
  if (!surah) {
    return {};
  }

  const t = await getTranslations();
  const title = t("Surah.name", { name: surah.nameArabic });
  const description = t("SurahPage.metaDescription", {
    name: surah.nameArabic,
    number: formatNumber(surah.number),
    place: t(`Surah.revelation.${surah.revelationPlace}`),
    ayahs: formatNumber(surah.ayahCount),
  });
  const pathname = surahPath(surah.number);

  return {
    title,
    description,
    alternates: { canonical: pathname },
    openGraph: await openGraph({ title, description, url: pathname }),
  };
}

export default async function SurahPage({ params }: Props) {
  const { id } = await params;
  const surah = findSurahByParam(id);
  if (!surah) {
    notFound();
  }

  const t = await getTranslations();
  const { previous, next } = adjacentSurahs(surah.number);

  const title = t("Surah.name", { name: surah.nameArabic });

  return (
    <>
      {/* The trail search results show above the title: the index, then this surah. */}
      <JsonLd
        data={{
          "@type": "BreadcrumbList",
          itemListElement: [
            { "@type": "ListItem", position: 1, name: t("Home.title"), item: absoluteUrl("/") },
            {
              "@type": "ListItem",
              position: 2,
              name: title,
              item: absoluteUrl(surahPath(surah.number)),
            },
          ],
        }}
      />
      <ReaderBoot />
      <Reader key={surah.number} surah={surah.number}>
        <article className="mx-auto max-w-3xl px-6 sm:px-8">
          <p className="pt-6">
            <Link
              href="/"
              className="-ms-1.5 inline-flex items-center gap-1 rounded-md px-1.5 py-1 text-sm text-muted-foreground hover:text-foreground"
            >
              <ChevronLeft aria-hidden="true" className="size-4 rtl:rotate-180" />
              {t("SurahPage.backToIndex")}
            </Link>
          </p>

          <header className="pt-8 pb-10 text-center sm:pt-12">
            <h1>
              <span className="surah-frame mx-auto block max-w-md font-naskh text-4xl leading-[1.6] font-bold sm:text-5xl sm:leading-[1.6]">
                <span className="surah-frame-star surah-frame-star-start">
                  <Star className="size-9" />
                </span>
                {title}
                <span className="surah-frame-star surah-frame-star-end">
                  <Star className="size-9" />
                </span>
              </span>
            </h1>
          </header>

          <section aria-labelledby="surah-details">
            <h2 id="surah-details" className="sr-only">
              {t("SurahPage.details")}
            </h2>
            <dl className="grid grid-cols-3 divide-x border-y text-center">
              <Detail term={t("SurahPage.order")}>{formatNumber(surah.number)}</Detail>
              <Detail term={t("SurahPage.ayahCount")}>{formatNumber(surah.ayahCount)}</Detail>
              <Detail term={t("SurahPage.revelation")}>
                {t(`Surah.revelation.${surah.revelationPlace}`)}
              </Detail>
            </dl>
          </section>

          <nav aria-label={t("SurahPage.pager")} className="mt-10 grid grid-cols-2 gap-4">
            {previous ? (
              <PagerLink surah={previous} label={t("SurahPage.previous")} direction="previous" />
            ) : (
              <span />
            )}
            {next ? <PagerLink surah={next} label={t("SurahPage.next")} direction="next" /> : null}
          </nav>
        </article>
      </Reader>
    </>
  );
}

function Detail({ term, children }: { term: string; children: React.ReactNode }) {
  return (
    <div className="flex flex-col-reverse justify-end gap-1 px-2 py-5">
      <dt className="text-sm text-muted-foreground">{term}</dt>
      <dd className="text-2xl font-medium">{children}</dd>
    </div>
  );
}

function PagerLink({
  surah,
  label,
  direction,
}: {
  surah: Surah;
  label: string;
  direction: "previous" | "next";
}) {
  const Chevron = direction === "previous" ? ChevronLeft : ChevronRight;

  return (
    <Link
      href={surahPath(surah.number)}
      rel={direction === "previous" ? "prev" : "next"}
      className={`group flex items-center gap-3 rounded-lg border px-4 py-3 transition-colors hover:bg-muted ${
        direction === "next" ? "flex-row-reverse text-end" : ""
      }`}
    >
      <Chevron
        aria-hidden="true"
        className="size-5 shrink-0 text-muted-foreground rtl:rotate-180"
      />
      <span className="min-w-0">
        <span className="block text-sm text-muted-foreground">{label}</span>
        <span className="block font-naskh text-2xl leading-[1.5]">{surah.nameArabic}</span>
      </span>
    </Link>
  );
}
