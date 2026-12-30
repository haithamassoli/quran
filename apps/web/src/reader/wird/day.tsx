import { CalendarCheck, Check } from "lucide-react";
import { useTranslations } from "next-intl";
import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { Lines } from "../hifz/parts";
import { useHifz } from "../hifz/store";
import type { Agenda, Item, On, Square, Stand, Which } from "./model";
import { icons, keyOf, Line, shareOf } from "./parts";
import { onDay, type Wird } from "./store";
import type { WirdWords } from "./words";

/** «الأربعاء ٣٠ ديسمبر، تم ٢ من ٤»: a day of the strip or of the calendar, in words. */
export function squareLabel(
  { day, whole }: Square,
  today: number,
  { t, n, day: named }: WirdWords,
) {
  const { state, done, asked } = whole;
  const how = !asked
    ? t(`state.${state === "paused" ? "paused" : "none"}`)
    : day > today
      ? t("wirdsCount", n(asked))
      : t("doneOf", { done: formatNumber(done), asked: formatNumber(asked) });
  return `${named(day, today)}، ${how}`;
}

/** How a wird stood on [day], as its mark and its word say it: a day to come, and one that was not a whole one. */
export function lookOf({ state, value }: Stand, day: number, today: number) {
  if (state === "due" && day > today) return "ahead";
  if (state === "due" && value > 0) return "part";
  // The day a wird began on is held against nobody, and what was read on it is told all the same.
  return state === "due" && day < today ? "missed" : state;
}

/** «حفظي» among the wirds of today, with its own state: its portion is recited there. `null` when it is not begun. */
export function useHifzToday({ t, amount }: WirdWords) {
  const { view } = useHifz();
  const lesson = useTranslations("Hifz.part");
  if (!view.started) return null;
  const { paused, done, total, minutes, runs } = view.today;
  const finished = total > 0 && runs.every((run) => run.done);
  const due = total > 0 && !finished && !paused;
  return {
    name: t("kind.hifz"),
    done: finished,
    due,
    paused,
    begun:
      due && done > 0
        ? t("doneOf", { done: formatNumber(done), asked: formatNumber(total) })
        : undefined,
    share: total ? done / total : 0,
    // A new lesson alone takes no minutes that could be told.
    what: !due ? t("hifzOpen") : minutes > 0 ? amount(minutes, false) : lesson("new"),
  };
}
export type HifzToday = ReturnType<typeof useHifzToday>;

/** The button of a wird that goes on with it, or that it is done. */
export function Act({
  name,
  done,
  begun,
  start,
  main,
  words: { t },
  act,
}: {
  /** What it goes on with, for a screen reader: every row has the same word on its button. */
  name: string;
  done: boolean;
  begun?: boolean;
  /** «ابدأ», for a portion that is recited rather than read. */
  start?: boolean;
  /** The one to go on with first. */
  main: boolean;
  words: WirdWords;
  act: () => void;
}) {
  if (done)
    return (
      <span className="wird-ok">
        <Check aria-hidden strokeWidth={2.5} className="size-4.5" />
        {t("legend.done")}
      </span>
    );
  const label = begun ? t("act.go") : start ? t("begin") : t("act.read");
  return (
    <button
      type="button"
      className="wird-act"
      data-main={main ? "" : undefined}
      aria-label={`${label} ${name}`}
      onClick={act}
    >
      {label}
    </button>
  );
}

/** A wird of today: its name and what to read lead to all about it, and its button goes on with it. */
export function Row({
  icon,
  name,
  what,
  share,
  begun,
  open,
  children,
}: {
  icon: keyof typeof icons | "hifz";
  name: string;
  what: string;
  /** How far it got, once [begun] says so in words; nothing for an open one, which has no end. */
  share?: number;
  begun?: string;
  open: () => void;
  children?: ReactNode;
}) {
  const Icon = icon === "hifz" ? CalendarCheck : icons[icon];
  return (
    <li className="wird-row wird-item">
      <button type="button" className="wird-go" onClick={open}>
        <span className="wird-tile">
          <Icon aria-hidden />
        </span>
        <Lines
          title={name}
          detail={
            <>
              {what}
              {begun && (
                <span className="wird-begun">
                  {share !== undefined && <Line share={share} />}
                  <span>{begun}</span>
                </span>
              )}
            </>
          }
        />
      </button>
      {children}
    </li>
  );
}

/** What was read of an item of an earlier day, or what one to come will ask. */
function past({ stand, ...pages }: Item, day: number, today: number, words: WirdWords) {
  const { value, target, state } = stand;
  if (state === "open") return value ? words.amount(value, stand.pages) : words.t("noAmount");
  return day < today && value > 0 && value < target
    ? words.progress(stand)
    : words.portion({ stand, ...pages });
}

/** «٥ صفحات و١٠ دقائق»: what the reader added to a day by hand. */
export function byHandOn({ read: { handPages, handMinutes, handTafsir } }: On, words: WirdWords) {
  const { t, amount } = words;
  return [
    handPages && amount(handPages, true),
    handMinutes && amount(handMinutes, false),
    handTafsir && `${amount(handTafsir, false)} ${t("kind.tafsir")}`,
  ]
    .filter(Boolean)
    .join(" و");
}

/**
 * The wirds of any day and how each stood: what an earlier one held, and what one to come will ask. With [open] each
 * leads to all about it.
 */
export function DayList({
  wird: { book, today },
  agenda: { day, items },
  words,
  open,
}: {
  wird: Wird;
  agenda: Agenda;
  words: WirdWords;
  open?: (which: Which) => void;
}) {
  const { t } = words;
  const hand = byHandOn(onDay(book, day, today), words);
  return (
    <>
      {items.length ? (
        <ul className="plan-rows">
          {items.map((item) => {
            const { stand } = item;
            const Icon = icons[stand.kind];
            const look = lookOf(stand, day, today);
            const inside = (
              <>
                <span className="wird-tile">
                  <Icon aria-hidden />
                </span>
                <Lines title={words.name(stand)} detail={past(item, day, today, words)} />
                {look !== "ahead" && look !== "open" && (
                  <span className="wird-said" data-state={look}>
                    {look === "done" && (
                      <Check aria-hidden strokeWidth={2.5} className="size-4.5" />
                    )}
                    {t(`state.${look}`)}
                  </span>
                )}
              </>
            );
            return (
              <li key={keyOf(stand)}>
                {open ? (
                  <button type="button" className="wird-row wird-item" onClick={() => open(stand)}>
                    {inside}
                  </button>
                ) : (
                  <div className="wird-row wird-item">{inside}</div>
                )}
              </li>
            );
          })}
        </ul>
      ) : (
        <p className="wird-card text-muted-foreground">{t("noneThatDay")}</p>
      )}
      {hand && (
        <p className="px-1 text-sm text-muted-foreground">{t("dayByHand", { amount: hand })}</p>
      )}
    </>
  );
}

/** What is read of a wird of today and how far it got, for its [Row]. */
export function rowOf(item: Item, words: WirdWords) {
  const { stand } = item;
  const { kind, state, value, target } = stand;
  const begun = value > 0 && state !== "done";
  return {
    icon: kind,
    name: words.name(stand),
    what: words.portion(item),
    share: target ? shareOf(stand) : undefined,
    begun: begun
      ? words.t("pagesRead", {
          pages: target
            ? words.t("progressOf", { value: formatNumber(value), target: formatNumber(target) })
            : words.amountAfter(value, stand.pages),
        })
      : undefined,
  };
}
