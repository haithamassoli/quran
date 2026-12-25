import { Bookmark, Check, Mic } from "lucide-react";
import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import { cookie } from "../cookie";
import { placeName } from "../similar/card";
import type { Catalog } from "../types";
import type { Place } from "./metrics";
import { outcomeOf } from "./outcome";
import type { Result } from "./progress";

const shape = cookie(47, 3);

/**
 * The answer to «how did it go?», large, over the figures that used to be a table of equal rows. «حفظ النتيجة» is here
 * because this is what it keeps; the voice has a button of its own beside the player.
 *
 * @param noted something was noted, whatever the reader dismissed since: [result] has the notes that still stand.
 * @param slips how many places the take mixed, `undefined` until they are known.
 */
export function TakeHero({
  catalog,
  result,
  place,
  noted,
  slips,
  saved,
  onSave,
}: {
  catalog: Catalog;
  result: Result;
  place?: Place;
  noted: boolean;
  slips?: number;
  saved: boolean;
  onSave: () => void;
}) {
  const t = useTranslations("Training");
  const surah = useTranslations("Surah");
  const outcome = outcomeOf(result.notes.length, noted, slips, result.verses > 0);
  const counts = outcome === "notes" || outcome === "slips";
  const count = outcome === "slips" ? (slips ?? 0) : result.notes.length;
  const Sign = outcome === "unheard" || outcome === "pending" ? Mic : Check;
  const seconds = formatNumber(result.seconds % 60);
  const figures = [
    surah("ayahs", { count: result.verses, formatted: formatNumber(result.verses) }),
    result.seconds < 60
      ? t("seconds", { seconds })
      : t("elapsed", { minutes: formatNumber(Math.floor(result.seconds / 60)), seconds }),
    ...(result.hints
      ? [t("uncovered", { count: result.hints, formatted: formatNumber(result.hints) })]
      : []),
  ];
  return (
    <section className="take-hero" data-outcome={outcome}>
      {/* The words go under the cookie where they are too large to stand beside it. */}
      <div className="flex flex-wrap items-center gap-4">
        <div className="take-cookie">
          {/* Each note dismissed or brought back turns it by one lobe, after which it looks as it did. */}
          <svg
            className="lobes"
            viewBox="0 0 100 100"
            aria-hidden="true"
            style={{ rotate: `${counts ? count * 40 : 0}deg` }}
          >
            <path d={shape} />
          </svg>
          {counts ? (
            <span aria-hidden="true">{formatNumber(count)}</span>
          ) : (
            <Sign className="sign" aria-hidden="true" />
          )}
        </div>
        {/* The count changes as notes are dismissed further down, out of a screen reader's sight. */}
        <div className="min-w-0 flex-1 basis-36" aria-live="polite" aria-atomic="true">
          {place && (
            <p className="text-sm font-medium">
              <bdi>{placeName(catalog, place.from)}</bdi>
              {Math.floor(place.from / 1000) !== Math.floor(place.to / 1000) ? (
                <>
                  {" – "}
                  <bdi>{placeName(catalog, place.to)}</bdi>
                </>
              ) : (
                place.from !== place.to && `–${formatNumber(place.to % 1000)}`
              )}
            </p>
          )}
          <h3 className="text-2xl leading-snug font-bold">
            {/* The number stands in the cookie, apart from its words; one and two are in the word itself. */}
            {counts && count > 2 && <span className="sr-only">{formatNumber(count)} </span>}
            {outcome === "notes" || outcome === "slips"
              ? t(`outcome.${outcome}`, { count })
              : t(`outcome.${outcome}`)}
          </h3>
          <p>{outcome === "unheard" ? t("unheardHint") : figures.join(" · ")}</p>
        </div>
      </div>
      {/* Of a take that was not recognized there is no result to keep. */}
      {outcome !== "unheard" && (
        <button className="pill self-start" type="button" disabled={saved} onClick={onSave}>
          {saved ? <Check aria-hidden /> : <Bookmark aria-hidden />}
          {t(saved ? "saved" : "save")}
        </button>
      )}
    </section>
  );
}
