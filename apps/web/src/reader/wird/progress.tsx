import { ChevronLeft, ChevronRight } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { wirdKhatmasDone } from "@/lib/quran";
import { weekOrder } from "../plan-days";
import { Segmented } from "../segmented";
import type { KhatmaView, Progress as Period, Span, Which } from "./model";
import { Figure, Halves, keyOf, pastWirdsOf } from "./parts";
import { onDay, type Wird } from "./store";
import { type WirdWords, weekdayOf } from "./words";

const spans: Span[] = ["week", "month", "year"];

/** The days of a [period], each a button that [pick]s it to see what it held. */
interface Days {
  period: Period;
  today: number;
  words: WirdWords;
  pick: (day: number) => void;
  picked: number | undefined;
}

/** The days of a week as bars: what was read over what was asked, behind it. */
function WeekBars({ period, today, words, pick, picked }: Days) {
  const { t } = words;
  const top = Math.max(1, ...period.bars.map(({ value, target }) => Math.max(value, target)));
  return (
    <ol className="wird-bars week">
      {period.bars.map((bar) => {
        const weekday = weekdayOf(bar.day);
        const name = words.weekday(weekday);
        return (
          <li key={bar.day}>
            <button
              type="button"
              className="wird-bar"
              data-state={bar.state}
              data-later={bar.day > today ? "" : undefined}
              aria-pressed={picked === bar.day}
              aria-label={`${name}: ${words.amount(bar.value, period.pages)}، ${t(`state.${bar.state}`)}`}
              onClick={() => pick(bar.day)}
            >
              <span className="wird-bar-track" style={{ height: `${(bar.target / top) * 100}%` }} />
              <span className="wird-bar-fill" style={{ height: `${(bar.value / top) * 100}%` }} />
            </button>
            <span aria-hidden>{words.initial(weekday)}</span>
          </li>
        );
      })}
    </ol>
  );
}

/** A month as a calendar from Saturday, each day in the colour of how it stood. */
function Calendar({ period, today, words, pick, picked }: Days) {
  const { t } = words;
  const blanks = weekOrder.indexOf(weekdayOf(period.first));
  return (
    <>
      <div className="wird-calendar" aria-hidden>
        {weekOrder.map((weekday) => (
          <span key={weekday} className="wird-calendar-head">
            {words.initial(weekday)}
          </span>
        ))}
      </div>
      <ol className="wird-calendar">
        {Array.from({ length: blanks }, (_, i) => (
          // biome-ignore lint/suspicious/noArrayIndexKey: empty cells before the first day, which never move.
          <li key={`blank-${i}`} aria-hidden />
        ))}
        {period.bars.map((bar, i) => (
          <li key={bar.day}>
            <button
              type="button"
              // Not judged yet, or never: what was read shows as a part all the same.
              data-state={bar.value > 0 && bar.state !== "done" ? "part" : bar.state}
              data-today={bar.day === today ? "" : undefined}
              aria-pressed={picked === bar.day}
              aria-label={`${words.date(bar.day, today)}: ${t(`state.${bar.state}`)}`}
              onClick={() => pick(bar.day)}
            >
              {formatNumber(i + 1)}
            </button>
          </li>
        ))}
      </ol>
      <ul className="wird-legend">
        {(["done", "part", "missed"] as const).map((state) => (
          <li key={state}>
            <i data-state={state} aria-hidden />
            {t(`legend.${state}`)}
          </li>
        ))}
      </ul>
    </>
  );
}

/** A year as a bar for each month. */
function YearBars({ period, words }: { period: Period; words: WirdWords }) {
  const { t } = words;
  const top = Math.max(1, ...period.bars.map(({ value }) => value));
  return (
    <>
      <ol className="wird-bars year">
        {period.bars.map((bar, i) => (
          <li key={bar.day}>
            <span className="wird-bar" data-state={bar.value ? "done" : "none"}>
              <span className="wird-bar-fill" style={{ height: `${(bar.value / top) * 100}%` }} />
            </span>
            <span aria-hidden>{formatNumber(i + 1)}</span>
            <span className="sr-only">{`${words.month(bar.day)}: ${words.amount(bar.value, period.pages)}`}</span>
          </li>
        ))}
      </ol>
      <p className="mt-2 text-center text-sm text-muted-foreground">
        {t(
          `yearCaption.${period.pages ? "pages" : period.kind === "tafsir" ? "tafsir" : "reading"}`,
        )}
      </p>
    </>
  );
}

/** What a day held, when it is tapped. */
function DayDetail({ wird, day, words }: { wird: Wird; day: number; words: WirdWords }) {
  const { t, amount } = words;
  const on = onDay(wird.book, day, wird.today);
  const { handPages, handMinutes, handTafsir } = on.read;
  const read = on.stands.filter((stand) => stand.value > 0);
  const hand = [
    handPages && amount(handPages, true),
    handMinutes && amount(handMinutes, false),
    handTafsir && `${amount(handTafsir, false)} ${t("kind.tafsir")}`,
  ]
    .filter(Boolean)
    .join(" و");
  return (
    <section className="wird-card" aria-live="polite">
      <h4 className="font-semibold">{words.day(day, wird.today)}</h4>
      {read.length ? (
        <ul className="mt-1 text-sm">
          {read.map((stand) => (
            <li key={keyOf(stand)}>
              {`${words.name(stand)}: ${
                stand.target ? words.progress(stand) : amount(stand.value, stand.pages)
              }`}
            </li>
          ))}
        </ul>
      ) : (
        <p className="mt-1 text-sm text-muted-foreground">{t("dayNothing")}</p>
      )}
      {hand && <p className="text-sm text-muted-foreground">{t("dayByHand", { amount: hand })}</p>}
    </section>
  );
}

/** What is left of the khatma under way, and the day it ends at this pace beside the one it was to end on. */
function khatmaLine(
  { left, expected, end }: KhatmaView,
  today: number,
  { t, n, amount, date }: WirdWords,
) {
  const rest = t("khatmaLeft", { pages: amount(left, true) });
  if (expected === null) return rest;
  const day = date(expected, today);
  if (end === null || end === expected) return `${rest} ${t("khatmaExpected", { day })}`;
  const days = t("lateDays", n(Math.abs(end - expected)));
  return `${rest} ${t(expected < end ? "khatmaEarly" : "khatmaLate", { day, days })}`;
}

/** «تقدّمي»: a wird over a week, a month or a year, and how it compares with the one before. */
export function Progress({
  wird,
  main,
  words,
  sideways,
}: {
  wird: Wird;
  /** The wird to show first. */
  main: Which | undefined;
  words: WirdWords;
  /** A low window: the chart is beside what is chosen and the figures. */
  sideways: boolean;
}) {
  const { book, record, khatma, today } = wird;
  const { t, amount, amountAfter } = words;
  const all = useTranslations("Progress");
  const past = pastWirdsOf(record);
  const [which, setWhich] = useState<Which>(main ?? past[0] ?? { kind: "reading", surah: null });
  const { kind, surah } = which;
  const [span, setSpan] = useState<Span>("week");
  const [ago, setAgo] = useState(0);
  const [picked, setPicked] = useState<number>();
  const period = JSON.parse(book.progress(kind, span, ago, today, surah)) as Period;
  const look = (change: () => void) => {
    change();
    setPicked(undefined);
  };
  const title =
    span === "week"
      ? ago === 0
        ? t("thisWeek")
        : ago === 1
          ? t("lastWeek")
          : words.month(period.first)
      : span === "month"
        ? words.month(period.first)
        : words.year(period.first);
  const sameMonth = words.month(period.first) === words.month(period.last);
  const subtitle =
    span === "week"
      ? t("range", {
          first: sameMonth
            ? formatNumber(new Date(period.first * 86400000).getUTCDate())
            : words.date(period.first, today),
          last: words.date(period.last, today),
        })
      : span === "month"
        ? words.year(period.first)
        : undefined;
  const measure = (value: number) => (period.pages ? amountAfter(value, true) : words.time(value));
  const difference = period.before === null ? null : period.total - period.before;
  const finished = wirdKhatmasDone(book);
  const days = { period, today, words, pick: setPicked, picked };
  const chart = (
    <>
      <div className="flex items-center gap-2">
        <button
          type="button"
          className="icon-btn plain"
          aria-label={t("earlier")}
          disabled={!period.earlier}
          onClick={() => look(() => setAgo(ago + 1))}
        >
          <ChevronLeft aria-hidden className="rtl:rotate-180" />
        </button>
        <div className="min-w-0 flex-1 text-center">
          <h3 className="font-bold">{title}</h3>
          {subtitle && <p className="text-sm text-muted-foreground">{subtitle}</p>}
        </div>
        <button
          type="button"
          className="icon-btn plain"
          aria-label={t("later")}
          disabled={ago === 0}
          onClick={() => look(() => setAgo(ago - 1))}
        >
          <ChevronRight aria-hidden className="rtl:rotate-180" />
        </button>
      </div>
      <section className="wird-card">
        {span === "week" ? (
          <WeekBars {...days} />
        ) : span === "month" ? (
          <Calendar {...days} />
        ) : (
          <YearBars period={period} words={words} />
        )}
      </section>
    </>
  );
  const figures = (
    <>
      <div className="grid grid-cols-2 gap-2">
        <Figure
          value={
            period.asked && !period.done
              ? t("noDay")
              : period.commitment !== null
                ? t("percent", { value: formatNumber(period.commitment) })
                : period.asked
                  ? t("progressOf", {
                      value: formatNumber(period.done),
                      target: formatNumber(period.asked),
                    })
                  : "—"
          }
          label={
            period.asked && !period.done
              ? all("commitment")
              : period.asked
                ? t("commitmentDays", {
                    done: formatNumber(period.done),
                    // «من يوم» and «من يومين» would hide the number the reader compares with.
                    asked:
                      period.asked > 2
                        ? t("daysCount", words.n(period.asked))
                        : formatNumber(period.asked),
                  })
                : t("noDays")
          }
        />
        <Figure
          // Pages turned in less than a minute are told alone.
          value={
            period.minutes
              ? words.time(period.minutes)
              : period.read
                ? amount(period.read, true)
                : t("legend.missed")
          }
          label={
            kind === "tafsir"
              ? t("timeTafsir")
              : !period.read
                ? all("time")
                : period.minutes
                  ? t("pagesRead", { pages: amountAfter(period.read, true) })
                  : all("pages")
          }
        />
      </div>
      {period.share !== null && period.share > 0 && (
        <p className="wird-card text-sm">
          {t("share", { percent: t("percent", { value: formatNumber(period.share) }) })}
        </p>
      )}
      {difference !== null && (
        <p className="wird-card text-sm">
          {difference > 0
            ? t("moreThan", { amount: measure(difference) })
            : difference < 0
              ? t("lessThan", { amount: measure(-difference) })
              : t("sameAs")}
        </p>
      )}
      {kind === "khatma" && khatma && (
        <section className="wird-card">
          <div className="flex items-baseline justify-between gap-2">
            <h4 className="font-semibold">{t("kind.khatma")}</h4>
            <span className="text-sm font-semibold text-primary">
              {khatma.percent
                ? t("percent", { value: formatNumber(khatma.percent) })
                : khatma.read
                  ? words.progress({ value: khatma.read, target: khatma.pages, pages: true })
                  : t("notBegun")}
            </span>
          </div>
          <div
            className="wird-line"
            role="progressbar"
            aria-valuenow={khatma.percent}
            aria-valuemin={0}
            aria-valuemax={100}
            aria-label={t("kind.khatma")}
          >
            <i style={{ width: `${khatma.percent}%` }} />
          </div>
          <p className="text-sm text-muted-foreground">
            {khatma.finished === null && khatmaLine(khatma, today, words)}
          </p>
        </section>
      )}
      {/* Apart from the khatma under way: they stay once it is given up. */}
      {kind === "khatma" && finished > 0 && (
        <p className="wird-card text-sm">
          {t("khatmasDone", { count: t("khatmasCount", words.n(finished)) })}
        </p>
      )}
    </>
  );
  return (
    <Halves
      first={
        <>
          <Segmented
            label={t("tab.progress")}
            className="plan-tabs"
            value={span}
            choices={spans.map((value) => ({ value, label: t(`span.${value}`) }))}
            onChange={(value) =>
              look(() => {
                setSpan(value);
                setAgo(0);
              })
            }
          />
          {past.length > 1 && (
            <fieldset className="flex flex-wrap gap-2">
              <legend className="sr-only">{t("title")}</legend>
              {past.map((value) => (
                <button
                  key={keyOf(value)}
                  type="button"
                  className="wird-chip-choice"
                  aria-pressed={keyOf(which) === keyOf(value)}
                  onClick={() => look(() => setWhich(value))}
                >
                  {words.name(value)}
                </button>
              ))}
            </fieldset>
          )}
          {!sideways && chart}
          {picked !== undefined && <DayDetail wird={wird} day={picked} words={words} />}
          {sideways && figures}
        </>
      }
      // In one column the chart is between what is chosen and the figures; beside them it is seen whole in a low window.
      second={sideways ? chart : figures}
    />
  );
}
