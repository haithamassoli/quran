import { ChevronLeft, ChevronRight } from "lucide-react";
import Link from "next/link";
import { getTranslations } from "next-intl/server";
import { Star } from "@/components/star";
import { formatNumber } from "@/lib/format";
import { adjacentSurahs, type Surah } from "@/lib/quran";
import { surahPath } from "@/lib/site";
import { surahPlace, uthmaniAyahs } from "@/reader/ayah-texts";

interface Props {
  surah: Surah;
  /** The ayahs to quote; none at the address of a page, a juz or a hizb, which shows others than the surah's first. */
  ayahs?: { first: number; last: number };
  /** The aim of the surah, a sentence. */
  goal?: string;
}

/**
 * A surah of more pages is quoted from its beginning only. All of al-Baqarah made its address six times as large, and
 * the mushaf, which has the whole of it anyway, came half a second later on a slow connection.
 */
const WHOLE_PAGES = 12;

/**
 * What a page of the mushaf says about [surah] in words: to screen readers and search engines beside the mushaf, and to
 * every reader while the site has no pack. Only a server with the pack has more than the facts of the surah to tell.
 */
export async function SurahArticle({ surah, ayahs, goal }: Props) {
  const t = await getTranslations();
  const place = surahPlace(surah.number);
  const whole = ayahs?.first === 1 && ayahs.last === surah.ayahCount;
  const long = whole && place !== undefined && place.last - place.first >= WHOLE_PAGES;
  const text = ayahs && uthmaniAyahs(surah.number, ayahs.first, long ? place.opening : ayahs.last);
  const { previous, next } = adjacentSurahs(surah.number);
  const title = t("Surah.name", { name: surah.nameArabic });

  return (
    <article className="mx-auto max-w-3xl px-6 sm:px-8">
      <p className="pt-6">
        <Link
          href="/surah"
          className="-ms-1.5 inline-flex items-center gap-1 rounded-md px-1.5 py-1 text-sm text-muted-foreground hover:text-foreground"
        >
          <ChevronLeft aria-hidden="true" className="size-4 rtl:rotate-180" />
          {t("SurahPage.backToIndex")}
        </Link>
      </p>

      <header className="pt-8 pb-10 text-center sm:pt-12">
        <h1>
          <span className="surah-frame mx-auto block max-w-md text-3xl leading-[1.6] font-bold sm:text-4xl sm:leading-[1.6]">
            <span className="surah-frame-star surah-frame-star-start">
              <Star size="size-9" />
            </span>
            {title}
            <span className="surah-frame-star surah-frame-star-end">
              <Star size="size-9" />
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
        {place && (
          <p className="mt-6 leading-8">
            {t("SurahPage.facts", {
              name: surah.nameArabic,
              number: formatNumber(surah.number),
              order: formatNumber(place.order),
              place: t(`Surah.revelation.${surah.revelationPlace}`),
              ayahs: formatNumber(surah.ayahCount),
              pages: place.last - place.first + 1,
              first: formatNumber(place.first),
              last: formatNumber(place.last),
              juz: formatNumber(place.juz),
            })}
          </p>
        )}
        {goal && (
          <p className="mt-2 leading-8">
            {t("SurahPage.goal")}: {goal}
          </p>
        )}
      </section>

      {text && (
        <section aria-labelledby="surah-text" className="mt-10">
          <h2 id="surah-text" className="text-xl font-bold">
            {whole
              ? t(long ? "SurahPage.opening" : "SurahPage.text", { name: surah.nameArabic })
              : t("SurahPage.ayahsText")}
          </h2>
          {/* One string, not an element for each ayah: the HTML carries it twice, once more for React. In the mushaf's own
              face alone: another one draws some of its tanween as other signs. It sets each number in its frame. */}
          <p className="quran-font mt-4 text-2xl leading-[2.2]">
            {text.map(({ ayah, text }) => `${text} ${formatNumber(ayah)}`).join(" ")}
          </p>
        </section>
      )}

      <nav aria-label={t("SurahPage.pager")} className="mt-10 grid grid-cols-2 gap-4">
        {previous ? (
          <PagerLink surah={previous} label={t("SurahPage.previous")} direction="previous" />
        ) : (
          <span />
        )}
        {next ? <PagerLink surah={next} label={t("SurahPage.next")} direction="next" /> : null}
      </nav>
    </article>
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
      className={`flex items-center gap-3 rounded-lg border px-4 py-3 transition-colors hover:bg-muted ${
        direction === "next" ? "flex-row-reverse text-end" : ""
      }`}
    >
      <Chevron
        aria-hidden="true"
        className="size-5 shrink-0 text-muted-foreground rtl:rotate-180"
      />
      <span className="min-w-0">
        <span className="block text-sm text-muted-foreground">{label}</span>
        <span className="block text-xl leading-[1.5] font-medium">{surah.nameArabic}</span>
      </span>
    </Link>
  );
}
