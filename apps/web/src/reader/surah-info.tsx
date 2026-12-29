import { BookOpen, ChevronLeft, Headphones } from "lucide-react";
import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import { readData } from "./data";
import { Sheet } from "./sheet";
import { useSurahTitle } from "./surah-title";
import type { Catalog, SurahFacts } from "./types";
import { useRead } from "./use-read";
import "./surah-info.css";

/**
 * The card of a surah: where it was revealed, its ayahs, its place in the order of revelation and its aim in a
 * sentence, with the ways to hear it and to study it. The surah's name opens it wherever it is written: on the banner
 * and at the top of a page (mushaf.tsx), above its first ayah in the text (study/surah-heading.tsx), and beside its row
 * in the index. The long texts, its names, its revelation and its virtues, stay in the word panel.
 *
 * What the catalog has is there at once. The rest is one small file for all the surahs: without it, offline before it
 * was kept, the card is whole without it, and says nothing of it.
 */
export function SurahInfo({
  catalog,
  surah,
  onStudy,
  onListen,
  onClose,
}: {
  catalog: Catalog;
  surah: number;
  /** «علوم السورة» of the word panel. */
  onStudy: () => void;
  /** Recites it from its first ayah; none while memorizing, where the voice would answer for the reader. */
  onListen?: () => void;
  onClose: () => void;
}) {
  const t = useTranslations("SurahInfo");
  const s = useTranslations("Surah");
  const r = useTranslations("Reader");
  const title = useSurahTitle(catalog, surah);
  const { data, failed } = useRead((signal) => readData<SurahFacts[]>("texts/surahs", signal));
  const info = catalog.surahs[surah - 1];
  if (!info) return null;
  const facts = data?.[surah - 1];
  // Kept for them until they are here, so that nothing moves as they come.
  const waits = !data && !failed;
  const place = s(info.place ? "revelation.madinah" : "revelation.makkah");
  return (
    <Sheet title={r("surahInfo", { name: info.name })} hideTitle onClose={onClose}>
      <div className="surah-info">
        <p
          aria-hidden="true"
          className="surah-info-title"
          data-calligraphy={title.calligraphy ? "" : undefined}
        >
          {title.calligraphy ? title.text : s("name", { name: info.name })}
        </p>
        <div className="surah-info-about">
          <dl className="surah-info-facts">
            <div>
              <dt>{t("revealed")}</dt>
              <dd>{place}</dd>
            </div>
            <div>
              <dt>{t("ayahs")}</dt>
              <dd>{formatNumber(info.count)}</dd>
            </div>
            {(facts || waits) && (
              <div>
                <dt>{t("order")}</dt>
                <dd>{facts ? formatNumber(facts.order) : "\u00a0"}</dd>
              </div>
            )}
          </dl>
          {(facts?.goal || waits) && (
            <section className="surah-info-goal">
              <h3>{t("goal")}</h3>
              <p data-waits={waits ? "" : undefined}>{facts?.goal}</p>
            </section>
          )}
        </div>
        <div className="surah-info-ways">
          <button type="button" className="surah-info-study" onClick={onStudy}>
            <BookOpen aria-hidden="true" className="size-6 shrink-0 text-primary" />
            <span className="min-w-0 flex-1">
              <span className="block text-[1.0625rem] font-medium">{t("study")}</span>
              <span className="block text-sm text-muted-foreground">{t("studySummary")}</span>
            </span>
            {/* On to the next, which is to the left. */}
            <ChevronLeft aria-hidden="true" className="size-5 shrink-0 text-muted-foreground" />
          </button>
          {onListen && (
            <button
              type="button"
              className="primary-btn min-h-14 text-[1.0625rem] font-bold"
              onClick={onListen}
            >
              <Headphones aria-hidden="true" />
              {t("listen")}
            </button>
          )}
        </div>
      </div>
    </Sheet>
  );
}
