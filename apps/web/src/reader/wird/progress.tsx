import { ChevronLeft, ChevronRight } from "lucide-react";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { Segmented } from "../segmented";
import type { Bar, Kind, Progress as Period, Span } from "./model";
import { Figure, pastWirdsOf } from "./parts";
import { onDay, type Wird } from "./store";
import { type WirdWords, weekdayOf, weekOrder } from "./words";

const spans: Span[] = ["week", "month", "year"];

/** The days of a week as bars: what was read over what was asked, behind it. */
function WeekBars({
  period,
  today,
  words,
  pick,
  picked,
}: {
  period: Period;
  today: number;
  words: WirdWords;
  pick: (day: number) => void;
  picked: number | undefined;
}) {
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
function Calendar({
  period,
  today,
  words,
  pick,
  picked,
}: {
  period: Period;
  today: number;
  words: WirdWords;
  pick: (day: number) => void;
  picked: number | undefined;
}) {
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
              aria-label={`${words.dayMonth(bar.day)}: ${t(`state.${bar.state}`)}`}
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
function YearBars({ period, kind, words }: { period: Period; kind: Kind; words: WirdWords }) {
  const { t } = words;
  const top = Math.max(1, ...period.bars.map(({ value }) => value));
  return (
    <>
      <ol className="wird-bars year">
        {period.bars.map((bar: Bar, i) => (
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
        {t(`yearCaption.${period.pages && kind === "reading" ? "pages" : kind}`)}
      </p>
    </>
  );
}

/** What a day held, when it is tapped. */
function DayDetail({ wird, day, words }: { wird: Wird; day: number; words: WirdWords }) {
  const { t, amount, amountAfter } = words;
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
      <h4 className="font-semibold">{words.day(day)}</h4>
      {read.length ? (
        <ul className="mt-1 text-sm">
          {read.map((stand) => (
            <li key={stand.kind}>
              {`${t(`kind.${stand.kind}`)}: ${
                stand.target
                  ? t("progressOf", {
                      value: formatNumber(stand.value),
                      target: amountAfter(stand.target, stand.pages),
                    })
                  : amount(stand.value, stand.pages)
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

/** «تقدّمي»: a wird over a week, a month or a year, and how it compares with the one before. */
export function Progress({
  wird,
  main,
  words,
}: {
  wird: Wird;
  /** The wird to show first. */
  main: Kind | undefined;
  words: WirdWords;
}) {
  const { book, record, khatma, today } = wird;
  const { t, amount, amountAfter } = words;
  const past = pastWirdsOf(record);
  const [kind, setKind] = useState<Kind>(main ?? past[0] ?? "reading");
  const [span, setSpan] = useState<Span>("week");
  const [ago, setAgo] = useState(0);
  const [picked, setPicked] = useState<number>();
  const period = JSON.parse(book.progress(kind, span, ago, today)) as Period;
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
            : words.dayMonth(period.first),
          last: words.dayMonth(period.last),
        })
      : span === "month"
        ? words.year(period.first)
        : undefined;
  const measure = (value: number) => (period.pages ? amountAfter(value, true) : words.time(value));
  const difference = period.before === null ? null : period.total - period.before;
  const finished = record.khatmas.length + (khatma?.finished != null ? 1 : 0);
  return (
    <div className="grid items-start gap-3 @3xl:grid-cols-2 @3xl:gap-4">
      <div className="flex flex-col gap-3">
        <Segmented
          label={t("tab.progress")}
          className="wird-tabs"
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
                key={value}
                type="button"
                className="wird-chip-choice"
                aria-pressed={kind === value}
                onClick={() => look(() => setKind(value))}
              >
                {t(`kind.${value}`)}
              </button>
            ))}
          </fieldset>
        )}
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
            <WeekBars
              period={period}
              today={today}
              words={words}
              pick={setPicked}
              picked={picked}
            />
          ) : span === "month" ? (
            <Calendar
              period={period}
              today={today}
              words={words}
              pick={setPicked}
              picked={picked}
            />
          ) : (
            <YearBars period={period} kind={kind} words={words} />
          )}
        </section>
        {picked !== undefined && <DayDetail wird={wird} day={picked} words={words} />}
      </div>
      <div className="flex flex-col gap-3">
        <div className="grid grid-cols-2 gap-2">
          <Figure
            value={
              period.commitment !== null
                ? t("percent", { value: formatNumber(period.commitment) })
                : period.asked
                  ? t("progressOf", {
                      value: formatNumber(period.done),
                      target: formatNumber(period.asked),
                    })
                  : "—"
            }
            label={
              period.asked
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
            value={words.time(period.minutes)}
            label={
              kind === "tafsir"
                ? t("timeTafsir")
                : t("pagesRead", { pages: amountAfter(period.read, true) })
            }
          />
        </div>
        {period.share !== null && (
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
                {t("percent", { value: formatNumber(khatma.percent) })}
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
              {khatma.finished === null && t("khatmaLeft", { pages: amount(khatma.left, true) })}
              {khatma.finished === null && khatma.expected !== null && " "}
              {khatma.finished === null &&
                khatma.expected !== null &&
                (khatma.end === null || khatma.end === khatma.expected
                  ? t("khatmaExpected", { day: words.dayMonth(khatma.expected) })
                  : khatma.expected < khatma.end
                    ? t("khatmaEarly", {
                        day: words.dayMonth(khatma.expected),
                        days: t("daysCount", words.n(khatma.end - khatma.expected)),
                      })
                    : t("khatmaLate", {
                        day: words.dayMonth(khatma.expected),
                        days: t("daysCount", words.n(khatma.expected - khatma.end)),
                      }))}
            </p>
          </section>
        )}
        {/* Apart from the khatma under way: they stay once it is given up. */}
        {kind === "khatma" && finished > 0 && (
          <p className="wird-card text-sm">
            {t("khatmasDone", { count: t("khatmasCount", words.n(finished)) })}
          </p>
        )}
      </div>
    </div>
  );
}
