import { type KeyboardEvent, useEffect, useRef } from "react";
import { flushSync } from "react-dom";
import { progressDays } from "@/lib/quran";
import type { Hifz } from "../hifz/store";
import { weekOrder } from "../plan-days";
import type { Wird } from "../wird/store";
import type { ActiveDay } from "./model";
import type { ProgressWords } from "./words";

const WEEKS = 53;
const WEEK = 7;
const levels = [0, 1, 2, 3];
/** The month of a week this near the newest has no room to its left for its name. */
const LAST_WEEKS = 2;

/** «١٥ دقيقة، ٥ صفحات، وسمّعت», of which only what is there is said. */
function held({ minutes, pages, recited, level }: ActiveDay, { t, wird }: ProgressWords) {
  if (!level) return t("idle");
  const read = [
    minutes > 0 && wird.amount(minutes, false),
    pages > 0 && wird.amount(pages, true),
  ].filter(Boolean);
  if (read.length) return recited ? t("alsoRecited", { read: read.join("، ") }) : read.join("، ");
  // A level beyond the one of a recitation: less than a minute was read, or a surah marked as read elsewhere.
  if (level > (recited ? 1 : 0)) return recited ? t("alsoRecited", { read: t("read") }) : t("read");
  return t("recitedDay");
}

/**
 * «النشاط»: the days of a year as squares, a column a week from Saturday down, the newest at the left. The arrows go by
 * day and by week from the chosen square, the only one that Tab stops at. A screen reader is given that one alone, with
 * a button to the day on either side of it, instead of 370.
 */
export function Activity({
  wird: { book, today },
  hifz,
  words,
  picked,
  pick,
}: {
  wird: Wird;
  hifz: Hifz;
  words: ProgressWords;
  /** The day the reader chose; none is today, whichever day that becomes. */
  picked: number | undefined;
  pick: (day: number) => void;
}) {
  const { t } = words;
  const map = useRef<HTMLDivElement>(null);
  // Turning the phone makes the map anew, at its newest week: the day that was chosen may be far from it.
  useEffect(() => {
    map.current
      ?.querySelector("[data-moved]")
      ?.scrollIntoView({ block: "nearest", inline: "nearest" });
  }, []);
  const days: ActiveDay[] = JSON.parse(progressDays(book, hifz.book, WEEKS, today));
  const first = today - days.length + 1;
  const chosen = days.find(({ day }) => day === picked) ?? days.at(-1);
  if (!chosen) return null;
  const clamp = (day: number) => Math.min(today, Math.max(first, day));
  const weekday = words.weekday(chosen.day, today);
  const text = held(chosen, words);

  function move(event: KeyboardEvent) {
    // Right to left: the week after is the column to the left.
    const steps: Record<string, number> = {
      ArrowUp: -1,
      ArrowDown: 1,
      ArrowRight: -WEEK,
      ArrowLeft: WEEK,
      Home: -days.length,
      End: days.length,
    };
    const step = steps[event.key];
    if (!step || !chosen) return;
    event.preventDefault();
    const day = clamp(chosen.day + step);
    // Shown to a screen reader before it takes the focus.
    flushSync(() => pick(day));
    map.current?.querySelector<HTMLElement>(`[data-day="${day}"]`)?.focus();
  }

  const months = days.flatMap(({ day }, i) => {
    const week = Math.floor(i / WEEK);
    return new Date(day * 86400000).getUTCDate() === 1 ? [{ day, week }] : [];
  });
  return (
    <div className="wird-card">
      {/* biome-ignore lint/a11y/useSemanticElements: a fieldset names a group of form fields, and these are days. */}
      <div role="group" aria-label={t("activity")} className="progress-map">
        <div className="progress-weekdays" aria-hidden>
          {weekOrder.map((day, i) => (
            <span key={day}>{i % 2 === 0 && words.wird.initial(day)}</span>
          ))}
        </div>
        <div className="progress-scroll">
          <div ref={map} className="progress-year">
            <div className="progress-months" aria-hidden>
              {months.map(({ day, week }) => (
                <span
                  key={day}
                  style={
                    week < WEEKS - LAST_WEEKS
                      ? { insetInlineStart: `calc(var(--cell) * ${week})` }
                      : { insetInlineEnd: 0 }
                  }
                >
                  {words.wird.month(day)}
                </span>
              ))}
            </div>
            <div className="progress-days">
              {days.map((each) => {
                const on = each === chosen;
                return (
                  <button
                    key={each.day}
                    type="button"
                    data-day={each.day}
                    data-level={each.level}
                    data-moved={each.day === picked ? "" : undefined}
                    tabIndex={on ? 0 : -1}
                    aria-hidden={!on}
                    aria-pressed={on}
                    aria-label={on ? `${weekday}، ${text}` : undefined}
                    onClick={() => pick(each.day)}
                    onKeyDown={move}
                  />
                );
              })}
            </div>
          </div>
        </div>
        {([-1, 1] as const).map((step) => (
          <button
            key={step}
            type="button"
            // The arrows do the same for who sees the map.
            tabIndex={-1}
            className="sr-only"
            disabled={clamp(chosen.day + step) === chosen.day}
            onClick={() => pick(clamp(chosen.day + step))}
          >
            {t(step < 0 ? "dayBefore" : "dayAfter")}
          </button>
        ))}
      </div>
      <div className="mt-3 flex min-h-10 flex-wrap items-center justify-between gap-x-3 gap-y-1">
        <p aria-live="polite">
          <span className="block font-semibold">{weekday}</span>
          <span className="block text-sm text-muted-foreground">{text}</span>
        </p>
        <p className="progress-legend" aria-hidden>
          {t("less")}
          {levels.map((level) => (
            <i key={level} data-level={level} />
          ))}
          {t("more")}
        </p>
      </div>
    </div>
  );
}
