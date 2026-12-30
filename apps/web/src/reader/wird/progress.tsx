import { ChevronLeft, ChevronRight } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { wirdKhatmasDone } from "@/lib/quran";
import { weekOrder } from "../plan-days";
import { Segmented } from "../segmented";
import { MonthDots, WeekTable } from "./board";
import { byHandOn, DayList } from "./day";
import type { Board, KhatmaView, Progress as Period, Span, Which } from "./model";
import { Figure, Halves, keyOf, pastWirdsOf } from "./parts";
import { agendaOf, onDay, type Wird } from "./store";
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

/** The days of the week over a calendar, for the eye alone: each day under them has its own name. */
const WeekLetters = ({ words }: { words: WirdWords }) => (
  <div className="wird-calendar" aria-hidden>
    {weekOrder.map((weekday) => (
      <span key={weekday} className="wird-calendar-head">
        {words.initial(weekday)}
      </span>
    ))}
  </div>
);

/** A month as a calendar from Saturday, each day in the colour of how it stood. */
function Calendar({ period, today, words, pick, picked }: Days) {
  const { t } = words;
  const blanks = weekOrder.indexOf(weekdayOf(period.first));
  return (
    <>
      <WeekLetters words={words} />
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

/** A year as a bar for each month, with its [value] in words, or in figures over it too. */
function YearBars({
  bars,
  caption,
  counts,
  words,
}: {
  bars: { day: number; value: number; label: string }[];
  caption: string;
  counts?: boolean;
  words: WirdWords;
}) {
  const top = Math.max(1, ...bars.map(({ value }) => value));
  return (
    <>
      <ol className="wird-bars year">
        {bars.map(({ day, value, label }, i) => (
          <li key={day}>
            {counts && <b aria-hidden>{value > 0 && formatNumber(value)}</b>}
            <span className="wird-bar" data-state={value ? "done" : "none"}>
              <span className="wird-bar-fill" style={{ height: `${(value / top) * 100}%` }} />
            </span>
            <span aria-hidden>{formatNumber(i + 1)}</span>
            <span className="sr-only">{`${words.month(day)}: ${label}`}</span>
          </li>
        ))}
      </ol>
      <p className="mt-2 text-center text-sm text-muted-foreground">{caption}</p>
    </>
  );
}

/** What a day held, when it is tapped. */
function DayDetail({ wird, day, words }: { wird: Wird; day: number; words: WirdWords }) {
  const { t, amount } = words;
  const on = onDay(wird.book, day, wird.today);
  const read = on.stands.filter((stand) => stand.value > 0);
  const hand = byHandOn(on, words);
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

/** The same of every wird there was, read or not. */
function BoardDay({ wird, day, words }: { wird: Wird; day: number; words: WirdWords }) {
  const { book, today } = wird;
  const agenda = agendaOf(book, day, today);
  return (
    <section className="flex flex-col gap-2" aria-live="polite">
      <div className="wird-title">
        <h4>{words.dayName(day, today)}</h4>
        <p>{words.dayLine(agenda, today)}</p>
      </div>
      <DayList wird={wird} agenda={agenda} words={words} />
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

/** How far the khatma under way is, and when it ends at this pace. */
export function KhatmaCard({
  khatma,
  today,
  words,
}: {
  khatma: KhatmaView;
  today: number;
  words: WirdWords;
}) {
  const { t } = words;
  return (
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
  );
}

/** The days that were kept, of those that asked for something, and what was read. */
function Figures({ of, tafsir, words }: { of: Board | Period; tafsir: boolean; words: WirdWords }) {
  const { t, amount, amountAfter } = words;
  const all = useTranslations("Progress");
  const { asked, done, commitment, minutes, read } = of;
  return (
    <>
      <Figure
        value={
          asked && !done
            ? t("noDay")
            : commitment !== null
              ? t("percent", { value: formatNumber(commitment) })
              : asked
                ? t("progressOf", { value: formatNumber(done), target: formatNumber(asked) })
                : "—"
        }
        label={
          asked && !done
            ? all("commitment")
            : asked
              ? t("commitmentDays", {
                  done: formatNumber(done),
                  // «من يوم» and «من يومين» would hide the number the reader compares with.
                  asked: asked > 2 ? t("daysCount", words.n(asked)) : formatNumber(asked),
                })
              : t("noDays")
        }
      />
      <Figure
        // Pages turned in less than a minute are told alone. They are of the mushaf, not of a tafsir.
        value={
          minutes ? words.time(minutes) : read && !tafsir ? amount(read, true) : t("legend.missed")
        }
        label={
          tafsir
            ? t("timeTafsir")
            : !read
              ? all("time")
              : minutes
                ? t("pagesRead", { pages: amountAfter(read, true) })
                : all("pages")
        }
      />
    </>
  );
}

/** «تقدّمي»: the wirds together or one of them, over a week, a month or a year. */
export function Progress({
  wird,
  words,
  sideways,
}: {
  wird: Wird;
  words: WirdWords;
  /** A low window: the chart is beside what is chosen and the figures. */
  sideways: boolean;
}) {
  const { book, record, khatma, today } = wird;
  const { t, amountAfter } = words;
  const past = pastWirdsOf(record);
  /** The one chosen, or all of them. */
  const [chosen, setChosen] = useState<Which>();
  const which: Which | undefined =
    chosen ?? (past.length > 1 ? undefined : (past[0] ?? { kind: "reading", surah: null }));
  const [span, setSpan] = useState<Span>("week");
  const [ago, setAgo] = useState(0);
  const [chosenDay, setPicked] = useState<number>();
  const board = which ? null : (JSON.parse(book.board(span, ago, today)) as Board);
  const one = which
    ? (JSON.parse(book.progress(which.kind, span, ago, today, which.surah)) as Period)
    : null;
  const shown = (board ?? one) as Board | Period;
  // The period moves on with the day while the page stays open.
  const picked =
    chosenDay !== undefined && chosenDay >= shown.first && chosenDay <= shown.last
      ? chosenDay
      : undefined;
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
          : words.month(shown.first)
      : span === "month"
        ? words.month(shown.first)
        : words.year(shown.first);
  const sameMonth = words.month(shown.first) === words.month(shown.last);
  const subtitle =
    span === "week"
      ? t("range", {
          first: sameMonth ? words.dayNumber(shown.first) : words.date(shown.first, today),
          last: words.date(shown.last, today),
        })
      : span === "month"
        ? words.year(shown.first)
        : undefined;
  const measure = (value: number) => (one?.pages ? amountAfter(value, true) : words.time(value));
  const difference = one && one.before !== null ? one.total - one.before : null;
  const finished = wirdKhatmasDone(book);
  const days = { today, words, pick: setPicked };
  // The month of all the wirds is read a day at a time, from today on.
  const boardDay = span === "month" ? (picked ?? (ago === 0 ? today : undefined)) : undefined;
  const chart = (
    <>
      <div className="flex items-center gap-2">
        <button
          type="button"
          className="icon-btn plain"
          aria-label={t("earlier")}
          disabled={!shown.earlier}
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
      {board && (
        <section className="wird-card wird-board">
          {span === "week" ? (
            <WeekTable board={board} today={today} title={title} words={words} />
          ) : span === "month" ? (
            <>
              <WeekLetters words={words} />
              <MonthDots
                {...days}
                board={board}
                blanks={weekOrder.indexOf(weekdayOf(board.first))}
                picked={boardDay}
              />
            </>
          ) : (
            <YearBars
              bars={board.days.map(({ day, whole: { done, asked } }) => ({
                day,
                value: done,
                label: asked
                  ? t("doneOf", { done: formatNumber(done), asked: formatNumber(asked) })
                  : t("state.none"),
              }))}
              caption={t("yearCaption.days")}
              counts
              words={words}
            />
          )}
        </section>
      )}
      {one && (
        <section className="wird-card">
          {span === "week" ? (
            <WeekBars {...days} period={one} picked={picked} />
          ) : span === "month" ? (
            <Calendar {...days} period={one} picked={picked} />
          ) : (
            <YearBars
              bars={one.bars.map(({ day, value }) => ({
                day,
                value,
                label: words.amount(value, one.pages),
              }))}
              caption={t(
                `yearCaption.${one.pages ? "pages" : one.kind === "tafsir" ? "tafsir" : "reading"}`,
              )}
              words={words}
            />
          )}
        </section>
      )}
    </>
  );
  const figures = (
    <>
      <div className="grid grid-cols-2 gap-2">
        <Figures of={shown} tafsir={one?.kind === "tafsir"} words={words} />
        {board && board.tafsir > 0 && (
          <div className="col-span-2">
            <Figure value={words.time(board.tafsir)} label={t("timeTafsir")} />
          </div>
        )}
      </div>
      {one && one.share !== null && one.share > 0 && (
        <p className="wird-card text-sm">
          {t("share", { percent: t("percent", { value: formatNumber(one.share) }) })}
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
      {(!which || which.kind === "khatma") && khatma && (
        <KhatmaCard khatma={khatma} today={today} words={words} />
      )}
      {/* Apart from the khatma under way: they stay once it is given up. */}
      {(!which || which.kind === "khatma") && finished > 0 && (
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
            <fieldset className="wird-chips">
              <legend className="sr-only">{t("title")}</legend>
              {[undefined, ...past].map((value) => (
                <button
                  key={value ? keyOf(value) : "all"}
                  type="button"
                  className="wird-chip-choice"
                  aria-pressed={value ? !!which && keyOf(which) === keyOf(value) : !which}
                  onClick={() => look(() => setChosen(value))}
                >
                  {value ? words.name(value) : t("all")}
                </button>
              ))}
            </fieldset>
          )}
          {!sideways && chart}
          {board && boardDay !== undefined && <BoardDay wird={wird} day={boardDay} words={words} />}
          {one && picked !== undefined && <DayDetail wird={wird} day={picked} words={words} />}
          {sideways && figures}
        </>
      }
      // In one column the chart is between what is chosen and the figures; beside them it is seen whole in a low window.
      second={sideways ? chart : figures}
    />
  );
}
