import { Check, Mic, Minus } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { pageStanding } from "@/lib/quran";
import { surahNames } from "../navigation/common";
import type { Catalog } from "../types";
import type { PageResult } from "./progress";
import { usePracticeSettings } from "./settings";

const standings = ["clean", "few", "many", "none"] as const;
type Standing = (typeof standings)[number];
const standingOf = (result?: PageResult) =>
  result
    ? (pageStanding(result.words, result.mistakes, result.hints) as Exclude<Standing, "none">)
    : "none";

/** Said without a colour: ✓, – or !; a page never tested is an empty frame. */
function Mark({ standing }: { standing: Standing }) {
  if (standing === "clean") return <Check aria-hidden strokeWidth={3.5} />;
  if (standing === "few") return <Minus aria-hidden strokeWidth={3.5} />;
  return standing === "many" ? <b aria-hidden>!</b> : null;
}

/**
 * «خريطة الحفظ»: the 604 pages by juz, each in the colour of its last recitation as a whole. A radio group: the page
 * chosen shows how it went at the foot, where it can be recited.
 */
export function PageMap({
  catalog,
  page: open,
  recite,
}: {
  catalog: Catalog;
  page: number;
  recite: (page: number) => void;
}) {
  const t = useTranslations("Training");
  const n = useTranslations("Navigation");
  const { pages = {} } = usePracticeSettings();
  const [chosen, choose] = useState(open);
  const here = useRef<HTMLElement>(null);
  useEffect(() => {
    // In a block: newer browsers return a promise here, which React would take for a clean-up.
    here.current?.scrollIntoView({ block: "start" });
  }, []);
  const counts = { clean: 0, few: 0, many: 0, none: 604 };
  for (const result of Object.values(pages)) {
    counts[standingOf(result)]++;
    counts.none--;
  }
  const result = pages[chosen];
  const went = result && [
    ...(result.mistakes
      ? [
          t("mistakeCount", {
            count: result.mistakes,
            formatted: formatNumber(result.mistakes),
          }),
        ]
      : []),
    ...(result.hints
      ? [t("hintCount", { count: result.hints, formatted: formatNumber(result.hints) })]
      : []),
  ];
  return (
    <>
      <p className="px-1 text-sm text-muted-foreground">{t("mapHint")}</p>
      <ul className="page-map-legend">
        {standings.map((standing) => (
          <li key={standing}>
            <span className="page-cell" data-standing={standing}>
              <Mark standing={standing} />
            </span>
            {t(`standing.${standing}`)}
            {/* In brackets, and none for nothing: an Arabic zero alone reads as a dot. */}
            {counts[standing] > 0 && (
              <span className="text-muted-foreground">({formatNumber(counts[standing])})</span>
            )}
          </li>
        ))}
      </ul>
      <div role="radiogroup" aria-label={t("map")}>
        {catalog.juz.map(({ juz, page: first }, i) => {
          const end = (catalog.juz[i + 1]?.page ?? 605) - 1;
          return (
            <section
              key={juz}
              // The first juz is in view already, under the hint.
              ref={juz > 1 && open >= first && open <= end ? here : undefined}
              className="scroll-mt-16 pb-4"
            >
              <h3 className="mb-2 px-1 text-sm font-medium text-muted-foreground">
                {n("part", { number: formatNumber(juz) })}
              </h3>
              <div className="page-map">
                {Array.from({ length: end - first + 1 }, (_, i) => first + i).map((page) => {
                  const standing = standingOf(pages[page]);
                  return (
                    <label key={page} className="page-cell" data-standing={standing}>
                      <input
                        type="radio"
                        name="page-map"
                        className="sr-only"
                        aria-label={t("pageStanding", {
                          page: formatNumber(page),
                          standing: t(`standing.${standing}`),
                        })}
                        aria-current={page === open ? "page" : undefined}
                        checked={page === chosen}
                        onChange={() => choose(page)}
                      />
                      {formatNumber(page)}
                      <Mark standing={standing} />
                    </label>
                  );
                })}
              </div>
            </section>
          );
        })}
      </div>
      <div className="page-map-foot">
        <p role="status" className="min-w-0 flex-1 text-sm text-muted-foreground">
          <span className="block truncate text-base font-medium text-foreground">
            {t("page", { page: formatNumber(chosen) })} · {surahNames(catalog, chosen)}
          </span>
          {result && went ? (
            // The counts go to a line of their own, whole, when the date leaves no room for them.
            <span className="flex flex-wrap gap-x-3">
              <span>
                {new Date(result.at).toLocaleDateString("ar-u-nu-arab", { dateStyle: "medium" })}
              </span>
              <span>{went.join(" · ") || t("standing.clean")}</span>
            </span>
          ) : (
            t("untested")
          )}
        </p>
        <button type="button" className="primary-btn" onClick={() => recite(chosen)}>
          <Mic aria-hidden />
          {t("recitePage")}
        </button>
      </div>
    </>
  );
}
