import { Minus, Plus } from "lucide-react";
import { type ReactNode, useId, useState } from "react";
import { formatNumber } from "@/lib/format";
import { listSurahs, nextRamadan } from "@/lib/quran";
import { Lines } from "../hifz/parts";
import { DayInput, Weekdays, weekOrder } from "../plan-days";
import { NumberField } from "../practice/fields";
import { Segmented } from "../segmented";
import { ReaderSwitch } from "../switch";
import { askedOf, DailyPortion, dailyPlan, KhatmaDays, portionOf } from "./khatma";
import type { Command, KhatmaPlan, Kind, Outlook, PlanCommand, Unit, Week } from "./model";
import { Halves, Stepper } from "./parts";
import { pagesOf, RangeField, rangeOf } from "./range";
import { outlookOf, type Wird } from "./store";
import { daysOf, goalOf, type WirdWords } from "./words";

interface Amounts {
  unit: Exclude<Unit, "open">;
  /** Of each day of the week, Sunday first. */
  amounts: number[];
  onChange: (amounts: number[]) => void;
  words: WirdWords;
}

const stepOf = (unit: Unit) => (unit === "pages" ? 1 : 5);

/** One amount for every day. */
function Daily({ unit, amounts, onChange, words: { t, unit: name } }: Amounts) {
  const step = stepOf(unit);
  const daily = Math.max(...amounts);
  return (
    <div className="wird-card">
      <Stepper
        value={daily}
        unit={t("aDay", { amount: name(daily, unit === "pages") })}
        label={t(`unit.${unit}`)}
        step={step}
        min={step}
        onChange={(value) => onChange(Array(7).fill(value))}
      />
    </div>
  );
}

/** An amount for each day of the week, Saturday first, when the reader wants it so ([byDay]). */
function ByDay({
  unit,
  amounts,
  onChange,
  words,
  byDay,
  setByDay,
}: Amounts & { byDay: boolean; setByDay: (on: boolean) => void }) {
  const { t } = words;
  const pages = unit === "pages";
  const step = stepOf(unit);
  return (
    <div className="wird-card flex flex-col gap-1">
      <label className="flex cursor-pointer items-center gap-3 py-1">
        <Lines title={t("byWeekday")} detail={t("byWeekdayHint")} />
        <ReaderSwitch
          checked={byDay}
          onChange={(on) => {
            setByDay(on);
            if (!on) onChange(Array(7).fill(Math.max(...amounts) || step));
          }}
        />
      </label>
      {byDay && (
        <ul className="divide-y divide-border">
          {weekOrder.map((weekday) => {
            const value = amounts[weekday] ?? 0;
            const name = words.weekday(weekday);
            const set = (next: number) =>
              onChange(amounts.map((old, i) => (i === weekday ? next : old)));
            return (
              <li key={weekday} className="flex items-center gap-2 py-1.5">
                <span className="min-w-0 flex-1">{name}</span>
                <button
                  type="button"
                  className="icon-btn plain"
                  aria-label={t("less1", { what: name })}
                  disabled={value <= 0}
                  onClick={() => set(Math.max(0, value - step))}
                >
                  <Minus aria-hidden />
                </button>
                <span className="w-14 text-center font-semibold tabular-nums">
                  {value ? words.short(value, pages) : t("rest")}
                </span>
                <button
                  type="button"
                  className="icon-btn plain text-primary"
                  aria-label={t("more1", { what: name })}
                  disabled={value >= 600}
                  onClick={() => set(Math.min(600, value + step))}
                >
                  <Plus aria-hidden />
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}

/** Of the reading alone, and not once a year or less often: the tafsir takes no reader through the mushaf. */
const LONGEST_KHATMA = 366;

/** «ثلاث ساعات وربع في الأسبوع، ختمة كل ٦ أسابيع تقريبًا», as shared/core works it out of the reader's pace. */
function weekLine(week: Week, unit: Unit, kind: Kind, words: WirdWords) {
  const { t, amount } = words;
  const sum = unit === "pages" ? amount(week.pages, true) : words.time(week.minutes);
  return week.khatma && kind === "reading" && week.khatma < LONGEST_KHATMA
    ? t("weekKhatma", { amount: sum, every: words.every(week.khatma) })
    : t("weekSum", { amount: sum });
}

/** «أوقف هذا الورد», asked once more: a khatma given up forgets its place. */
function End({ words: { t }, hint, end }: { words: WirdWords; hint: string; end: () => void }) {
  const [asking, setAsking] = useState(false);
  return (
    <div className="mt-2 px-1">
      {asking ? (
        <div className="flex flex-wrap gap-2">
          <button type="button" className="pill text-destructive" onClick={end}>
            {t("endYes")}
          </button>
          <button type="button" className="pill" onClick={() => setAsking(false)}>
            {t("cancel")}
          </button>
        </div>
      ) : (
        <button type="button" className="pill text-destructive" onClick={() => setAsking(true)}>
          {t("end")}
        </button>
      )}
      <p className="mt-1 text-sm text-muted-foreground">{hint}</p>
    </div>
  );
}

/** What the plan comes to, and the way to keep it, under the thumb. */
function Foot({
  outcome,
  outlook,
  words: { t, amountAfter },
  children,
}: {
  outcome: string | null;
  outlook: Outlook | null;
  words: WirdWords;
  children: ReactNode;
}) {
  return (
    <div className="plan-foot flex-wrap">
      {outcome && (
        <p className="w-full px-1 text-center text-sm" aria-live="polite">
          {outcome}
          {outlook?.prayer != null && (
            <span className="block text-muted-foreground">
              {t("perPrayer", { pages: amountAfter(outlook.prayer, true) })}
            </span>
          )}
          {outlook?.paused && (
            <span className="block text-muted-foreground">{t("whilePaused")}</span>
          )}
        </p>
      )}
      {children}
    </div>
  );
}

/** What each form is told: [start] is what an offer has, for a wird that is not made yet. */
interface Form {
  wird: Wird;
  words: WirdWords;
  start?: PlanCommand;
  /** A wird the reader has is changed here, and can be given up. */
  fresh?: boolean;
  done: () => void;
}

/** «ورد القراءة» and «ورد التفسير»: the unit, the amount by weekday, or open. */
export function GoalEdit({
  kind,
  wird: { book, record, today, send },
  words,
  start,
  fresh,
  done,
}: Form & { kind: "reading" | "tafsir" }) {
  const { t } = words;
  const goal = goalOf(record, { kind, surah: null });
  const from = start?.type === "goal" && start.kind === kind ? start : goal;
  const usual = kind === "tafsir" ? 10 : 15;
  const [unit, setUnit] = useState<Unit>(from?.unit ?? "minutes");
  /** What the amounts are of, also while «مفتوح» hides them. */
  const [counted, setCounted] = useState<Unit>(unit === "open" ? "minutes" : unit);
  const [amounts, setAmounts] = useState<number[]>(
    from?.amounts.some((value) => value > 0) ? from.amounts : Array(7).fill(usual),
  );
  const [byDay, setByDay] = useState(() => amounts.some((value) => value !== amounts[0]));
  const units: Unit[] = kind === "tafsir" ? ["minutes", "open"] : ["minutes", "pages", "open"];
  const week = unit === "open" ? null : (JSON.parse(book.week(unit, amounts, today)) as Week);
  const command: PlanCommand = {
    type: "goal",
    kind,
    unit,
    amounts: unit === "open" ? Array(7).fill(0) : amounts,
  };
  const save = (command: Command) => {
    if (send(command)) done();
  };
  const asked = { amounts, onChange: setAmounts, words };
  return (
    <Halves
      form
      first={
        <>
          <Segmented
            label={t(`editKind.${kind}`)}
            className="plan-tabs"
            value={unit}
            choices={units.map((value) => ({ value, label: t(`unit.${value}`) }))}
            onChange={(next) => {
              // Minutes and pages are different amounts: a quarter of an hour is not fifteen pages.
              if (next !== "open" && next !== counted) {
                setAmounts(Array(7).fill(next === "pages" ? 5 : usual));
                setCounted(next);
                setByDay(false);
              }
              setUnit(next);
            }}
          />
          {unit === "open" ? (
            <p className="wird-card text-muted-foreground">
              {t(kind === "tafsir" ? "openHintTafsir" : "openHint")}
            </p>
          ) : (
            !byDay && <Daily unit={unit} {...asked} />
          )}
        </>
      }
      second={
        <>
          {unit !== "open" && <ByDay unit={unit} {...asked} byDay={byDay} setByDay={setByDay} />}
          {goal && !fresh && (
            <End words={words} hint={t("endHint")} end={() => save({ type: "end", kind })} />
          )}
        </>
      }
      foot={
        <Foot
          outcome={week && weekLine(week, unit, kind, words)}
          outlook={outlookOf(book, command, today)}
          words={words}
        >
          <button
            type="button"
            className="primary-btn wird-main flex-1"
            disabled={unit !== "open" && amounts.every((value) => value === 0)}
            onClick={() => save(command)}
          >
            {t("save")}
          </button>
        </Foot>
      }
    />
  );
}

const everyDay = [0, 1, 2, 3, 4, 5, 6];
const FRIDAY = 5;
const KAHF = 18;

/** A surah on days of its own. [surah] is the one to change; without it the reader chooses one. */
export function SurahEdit({
  surah: only,
  wird: { book, record, today, send },
  words,
  start,
  done,
}: Form & { surah?: number }) {
  const { t, amount } = words;
  const id = useId();
  const daysNow = (surah: number) => daysOf(goalOf(record, { kind: "surah", surah }));
  const offered = start?.type === "surah" ? start : null;
  const [surah, setSurah] = useState(only ?? offered?.surah ?? KAHF);
  const [weekdays, setWeekdays] = useState<number[]>(() => {
    if (offered) return offered.weekdays;
    const now = daysNow(surah);
    return now.length ? now : [FRIDAY];
  });
  const command: PlanCommand = { type: "surah", surah, weekdays };
  const outlook = outlookOf(book, command, today);
  const save = (command: Command) => {
    if (send(command)) done();
  };
  const days = (
    <fieldset className="wird-card flex flex-col gap-3">
      <legend className="sr-only">{t("khatmaDays")}</legend>
      <div className="flex items-center justify-between gap-2">
        <p className="font-semibold" aria-hidden>
          {t("khatmaDays")}
        </p>
        <button
          type="button"
          className="pill bg-muted"
          disabled={weekdays.length === 7}
          onClick={() => setWeekdays(everyDay)}
        >
          {t("everyDay")}
        </button>
      </div>
      <Weekdays days={weekdays} initial={words.initial} onChange={setWeekdays} />
    </fieldset>
  );
  return (
    <Halves
      form
      first={
        only === undefined ? (
          <div className="wird-card">
            <label htmlFor={id} className="flex min-w-0 items-center justify-between gap-2">
              <span className="font-semibold">{t("kind.surah")}</span>
              <select
                id={id}
                className="pill bg-muted"
                value={surah}
                onChange={(event) => {
                  const next = Number(event.target.value);
                  const now = daysNow(next);
                  setSurah(next);
                  // One the reader has already is shown on the days it is on.
                  if (now.length) setWeekdays(now);
                }}
              >
                {listSurahs().map(({ number, nameArabic }) => (
                  <option key={number} value={number}>
                    {`${formatNumber(number)}. ${nameArabic}`}
                  </option>
                ))}
              </select>
            </label>
          </div>
        ) : (
          days
        )
      }
      second={
        only === undefined ? (
          days
        ) : (
          <End
            words={words}
            hint={t("endHint")}
            end={() => save({ type: "surah", surah, weekdays: [] })}
          />
        )
      }
      foot={
        <Foot
          outcome={
            outlook &&
            t("surahEach", {
              pages: amount(outlook.target, true),
              day: outlook.from === today ? t("surahToday") : words.day(outlook.from, today),
            })
          }
          // A surah is read in one sitting more often than after each prayer.
          outlook={outlook && { ...outlook, prayer: null }}
          words={words}
        >
          <button
            type="button"
            className="primary-btn wird-main flex-1"
            onClick={() => save(command)}
          >
            {t("save")}
          </button>
        </Foot>
      }
    />
  );
}

type Within = "month" | "twoMonths" | "ramadan" | "date";

/**
 * «ورد الختمة»: by a day to finish on, Ramadan among them, or so many pages a day; through which part of the mushaf, on
 * which days, and from which page. Another part is another khatma, and the reader is asked before the place in the one
 * under way is lost.
 */
export function KhatmaEdit({
  wird: { book, record, khatma, today, send },
  words,
  start,
  fresh,
  done,
}: Form) {
  const { t } = words;
  const id = useId();
  const going = khatma && khatma.finished === null ? khatma : null;
  const offered = start?.type === "khatma" || start?.type === "plan" ? start.plan : null;
  const [first, last] = nextRamadan(today) as [number, number];
  const [plannedEnd] = useState(offered ? offered.end : going ? going.end : today + 29);
  const [by, setBy] = useState<"date" | "rate">(plannedEnd ? "date" : "rate");
  const [end, setEnd] = useState(plannedEnd ?? today + 29);
  const [within, setWithin] = useState<Within>(
    end === last
      ? "ramadan"
      : end === today + 29
        ? "month"
        : end === today + 59
          ? "twoMonths"
          : "date",
  );
  const [chosen, setPortion] = useState(() => portionOf(offered ?? (going ? record.khatma : null)));
  const [weekdays, setWeekdays] = useState<number[]>(() => {
    const on = offered?.weekdays ?? daysOf(goalOf(record, { kind: "khatma", surah: null }));
    return on.length ? on : everyDay;
  });
  const [range, setRange] = useState(() =>
    going && !offered ? rangeOf(going.first, going.last) : ({ of: "whole" } as const),
  );
  const [firstPage, lastPage] = pagesOf(range);
  const same = (of: number, to: number) => going?.first === of && going.last === to;
  /** Where the reader is in a part of the mushaf: on from the page of the khatma under way, when it is that part. */
  const placeIn = (of: number, to: number) => (going && same(of, to) ? going.next : of);
  // Until the reader says another page it is the one the record knows, which another device can move meanwhile. The
  // page chosen in the preview is for a new khatma alone: one that another device began in the meantime keeps its own.
  const [offeredAt, setOfferedAt] = useState(start?.type === "khatma" ? start.at : null);
  const [said, setSaid] = useState<number | null>(null);
  const at = said ?? (same(firstPage, lastPage) ? null : offeredAt) ?? placeIn(firstPage, lastPage);
  // The choice itself stays, so that looking at a surah and going back to the whole mushaf does not make it smaller.
  const portion = askedOf(chosen, firstPage, lastPage);
  const [asking, setAsking] = useState(false);
  const begun = going !== null && same(firstPage, lastPage) && going.from <= today;
  const ramadan = by === "date" && within === "ramadan";
  // One under way goes on until the end of Ramadan rather than stopping until it comes.
  const starts = ramadan && !begun ? Math.max(first, today) : today;
  const plan: KhatmaPlan =
    by === "date" ? { end: ramadan ? last : end, weekdays } : { ...dailyPlan(portion), weekdays };
  const command: PlanCommand = same(firstPage, lastPage)
    ? { type: "plan", plan, at: at === going?.next ? null : at, from: starts }
    : { type: "khatma", plan, from: starts, at, first: firstPage, last: lastPage };
  const outlook = outlookOf(book, command, today);
  const save = (next: Command) => {
    if (send(next)) done();
  };
  const choose = (value: Within) => {
    setWithin(value);
    if (value === "month") setEnd(today + 29);
    if (value === "twoMonths") setEnd(today + 59);
  };
  return (
    <Halves
      form
      first={
        <>
          <Segmented
            label={t("editKind.khatma")}
            className="plan-tabs"
            value={by}
            choices={[
              { value: "date", label: t("khatmaByDate") },
              { value: "rate", label: t("khatmaByRate") },
            ]}
            onChange={setBy}
          />
          {by === "date" ? (
            <div className="wird-card flex flex-col gap-3">
              <p className="font-semibold">{t("khatmaIn")}</p>
              <Segmented
                label={t("khatmaIn")}
                value={within === "date" ? undefined : within}
                choices={(["month", "twoMonths", "ramadan"] as const).map((value) => ({
                  value,
                  label: t(`khatmaWithin.${value}`),
                }))}
                onChange={choose}
              />
              <div className="flex items-center justify-between gap-2">
                <label htmlFor={id} className="text-sm text-muted-foreground">
                  {words.day(ramadan ? last : end, today)}
                </label>
                <DayInput
                  id={id}
                  day={ramadan ? last : end}
                  from={today}
                  onChange={(day) => {
                    setWithin("date");
                    setEnd(day);
                  }}
                />
              </div>
              {ramadan && !begun && (
                <p className="text-sm text-muted-foreground">
                  {t("khatmaRamadanHint", {
                    first: words.date(first, last),
                    last: words.date(last, today),
                  })}
                </p>
              )}
            </div>
          ) : (
            <DailyPortion
              portion={portion}
              onChange={setPortion}
              first={firstPage}
              last={lastPage}
              words={words}
              command={command}
              book={book}
              today={today}
            />
          )}
          <p className="px-1 text-sm text-muted-foreground">
            {t(by === "date" ? "missByDate" : "missByRate")}
          </p>
        </>
      }
      second={
        <>
          <RangeField
            range={range}
            onChange={(next) => {
              setRange(next);
              setSaid(null);
              setOfferedAt(null);
              setAsking(false);
            }}
            words={words}
          />
          <fieldset className="wird-card flex flex-col gap-2">
            <legend className="sr-only">{t("khatmaDays")}</legend>
            <p className="font-semibold" aria-hidden>
              {t("khatmaDays")}
            </p>
            <Weekdays days={weekdays} initial={words.initial} onChange={setWeekdays} />
          </fieldset>
          <div className="wird-card">
            <NumberField
              label={t("khatmaAt")}
              min={firstPage}
              max={lastPage}
              value={at}
              onChange={setSaid}
            />
          </div>
          <KhatmaDays book={book} today={today} command={command} words={words} />
          {going && !fresh && (
            <End
              words={words}
              hint={t("endKhatmaHint")}
              end={() => save({ type: "end", kind: "khatma" })}
            />
          )}
        </>
      }
      foot={
        <Foot
          outcome={
            asking
              ? t("dropsPlace")
              : outlook?.end != null
                ? plan.quarters
                  ? t("khatmaEnd", { day: words.day(outlook.end, today) })
                  : t("khatmaBy", {
                      day: words.day(outlook.end, today),
                      pages: words.amountAfter(outlook.target, true),
                    })
                : null
          }
          outlook={asking ? null : outlook}
          words={words}
        >
          <button
            type="button"
            className="primary-btn wird-main flex-1"
            onClick={(event) => {
              if (outlook?.drops && !asking) setAsking(true);
              // The question comes where «حفظ» was: the second click of a double one is no answer to it.
              else if (!asking || event.detail < 2) save(command);
            }}
          >
            {t(asking ? "khatmaAgain" : "save")}
          </button>
          {asking && (
            <button
              type="button"
              className="pill tonal wird-main flex-1"
              onClick={() => setAsking(false)}
            >
              {t("cancel")}
            </button>
          )}
        </Foot>
      }
    />
  );
}
