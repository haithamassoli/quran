import { Minus, Plus } from "lucide-react";
import { useId, useState } from "react";
import { nextRamadan } from "@/lib/quran";
import { NumberField } from "../practice/fields";
import { Segmented } from "../segmented";
import { ReaderSwitch } from "../switch";
import type { Command, Goal, KhatmaPlan, Kind, Unit, Week, WirdRecord } from "./model";
import { Stepper } from "./parts";
import type { Wird } from "./store";
import { type WirdWords, weekOrder } from "./words";

const isoDay = (day: number) => new Date(day * 86400000).toISOString().slice(0, 10);

/** The goal in force: the last version, as each change takes the place of the ones of the same day and later. */
export const goalOf = (record: WirdRecord, kind: "reading" | "tafsir"): Goal | undefined =>
  record[kind].at(-1);

/** What a wird asks, under its name in the list of wirds: «١٥ دقيقة في اليوم», or its week when the days differ. */
export function goalSummary(goal: Goal | undefined, words: WirdWords) {
  const { t, amount } = words;
  if (!goal || goal.unit === "open") return t("unit.open");
  const pages = goal.unit === "pages";
  const [first = 0] = goal.amounts;
  if (goal.amounts.every((value) => value === first))
    return t("aDay", { amount: amount(first, pages) });
  const sum = goal.amounts.reduce((all, value) => all + value, 0);
  return t("weekSum", { amount: pages ? amount(sum, true) : words.time(sum) });
}

/** One amount a day, or one for each day of the week, Saturday first. */
function Amounts({
  unit,
  amounts,
  onChange,
  words,
}: {
  unit: Exclude<Unit, "open">;
  amounts: number[];
  onChange: (amounts: number[]) => void;
  words: WirdWords;
}) {
  const { t } = words;
  const pages = unit === "pages";
  const step = pages ? 1 : 5;
  const [first = 0] = amounts;
  const [byDay, setByDay] = useState(() => amounts.some((value) => value !== first));
  const daily = Math.max(...amounts);
  return (
    <>
      {!byDay && (
        <div className="wird-card">
          <Stepper
            value={daily}
            unit={t("aDay", { amount: words.unit(daily, pages) })}
            label={t(`unit.${unit}`)}
            step={step}
            min={step}
            onChange={(value) => onChange(Array(7).fill(value))}
          />
        </div>
      )}
      <div className="wird-card flex flex-col gap-1">
        <label className="flex cursor-pointer items-center gap-3 py-1">
          <span className="min-w-0 flex-1">
            <span className="block font-semibold">{t("byWeekday")}</span>
            <span className="block text-sm text-muted-foreground">{t("byWeekdayHint")}</span>
          </span>
          <ReaderSwitch
            checked={byDay}
            onChange={(on) => {
              setByDay(on);
              if (!on) onChange(Array(7).fill(daily || step));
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
    </>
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

/** «ورد القراءة» and «ورد التفسير»: the unit, the amount by weekday, or open. */
export function GoalEdit({
  kind,
  wird: { book, record, today, send },
  words,
  done,
}: {
  kind: "reading" | "tafsir";
  wird: Wird;
  words: WirdWords;
  done: () => void;
}) {
  const { t } = words;
  const goal = goalOf(record, kind);
  const [unit, setUnit] = useState<Unit>(goal?.unit ?? "minutes");
  /** What the amounts are of, also while «مفتوح» hides them. */
  const [counted, setCounted] = useState<Unit>(unit === "open" ? "minutes" : unit);
  const [amounts, setAmounts] = useState<number[]>(
    goal?.amounts.some((value) => value > 0) ? goal.amounts : Array(7).fill(15),
  );
  const units: Unit[] = kind === "tafsir" ? ["minutes", "open"] : ["minutes", "pages", "open"];
  const week = unit === "open" ? null : (JSON.parse(book.week(unit, amounts, today)) as Week);
  const save = (command: Command) => {
    if (send(command)) done();
  };
  return (
    <div className="wird-form">
      <Segmented
        label={t(`editKind.${kind}`)}
        className="wird-tabs"
        value={unit}
        choices={units.map((value) => ({ value, label: t(`unit.${value}`) }))}
        onChange={(next) => {
          // Minutes and pages are different amounts: a quarter of an hour is not fifteen pages.
          if (next !== "open" && next !== counted) {
            setAmounts(Array(7).fill(next === "pages" ? 5 : 15));
            setCounted(next);
          }
          setUnit(next);
        }}
      />
      {unit === "open" ? (
        <p className="wird-card text-muted-foreground">
          {t(kind === "tafsir" ? "openHintTafsir" : "openHint")}
        </p>
      ) : (
        <Amounts key={unit} unit={unit} amounts={amounts} onChange={setAmounts} words={words} />
      )}
      {week && (
        <p className="px-1 text-sm text-muted-foreground">{weekLine(week, unit, kind, words)}</p>
      )}
      {goal && <End words={words} hint={t("endHint")} end={() => save({ type: "end", kind })} />}
      <div className="wird-foot">
        <button
          type="button"
          className="primary-btn wird-main flex-1"
          disabled={unit !== "open" && amounts.every((value) => value === 0)}
          onClick={() =>
            save({
              type: "goal",
              kind,
              unit,
              amounts: unit === "open" ? Array(7).fill(0) : amounts,
            })
          }
        >
          {t("save")}
        </button>
      </div>
    </div>
  );
}

type Within = "month" | "twoMonths" | "ramadan" | "date";

/** «ورد الختمة»: by a day to finish on, Ramadan among them, or so many pages a day; on which days; and from which page. */
export function KhatmaEdit({
  wird: { book, record, khatma, today, send },
  words,
  done,
}: {
  wird: Wird;
  words: WirdWords;
  done: () => void;
}) {
  const { t } = words;
  const id = useId();
  const going = khatma && khatma.finished === null ? khatma : null;
  const days = record.khatmaDays.at(-1);
  const [by, setBy] = useState<"date" | "rate">(going && !going.end ? "rate" : "date");
  const [end, setEnd] = useState(going?.end ?? today + 29);
  const [within, setWithin] = useState<Within>(() =>
    !going?.end ? "month" : going.end === nextRamadan(today)[1] ? "ramadan" : "date",
  );
  const [rate, setRate] = useState(record.khatma?.rate ?? 20);
  const [weekdays, setWeekdays] = useState<number[]>(() => {
    const on = (days?.amounts ?? []).flatMap((value, day) => (value > 0 ? [day] : []));
    return on.length ? on : [0, 1, 2, 3, 4, 5, 6];
  });
  const [at, setAt] = useState(going?.next ?? 1);
  const [first, last] = nextRamadan(today) as [number, number];
  const begun = going !== null && going.from <= today;
  const ramadan = by === "date" && within === "ramadan";
  // One under way goes on until the end of Ramadan rather than stopping until it comes.
  const starts = ramadan && !begun ? first : today;
  const plan: KhatmaPlan =
    by === "date" ? { end: ramadan ? last : end, weekdays } : { rate, weekdays };
  const command: Command =
    going !== null
      ? { type: "plan", plan, at: at === going.next ? null : at, from: starts }
      : { type: "khatma", plan, from: starts, at };
  // What the plan comes to, from the record it would make: shared/core spreads the pages over the days.
  const after = book.after(JSON.stringify(command), today);
  const planned = JSON.parse(after.record()) as WirdRecord;
  const view = after.khatma(today);
  const expected = view ? (JSON.parse(view) as { expected: number | null }).expected : null;
  const save = (next: Command) => {
    if (send(next)) done();
  };
  const choose = (value: Within) => {
    setWithin(value);
    if (value === "month") setEnd(today + 29);
    if (value === "twoMonths") setEnd(today + 59);
  };
  return (
    <div className="wird-form">
      <Segmented
        label={t("editKind.khatma")}
        className="wird-tabs"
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
              {words.day(ramadan ? last : end)}
            </label>
            <input
              id={id}
              type="date"
              className="wird-date"
              min={isoDay(today)}
              value={isoDay(ramadan ? last : end)}
              onChange={(e) => {
                // An emptied field keeps the day it had.
                const day = Date.parse(e.target.value);
                if (Number.isNaN(day)) return;
                setWithin("date");
                setEnd(day / 86400000);
              }}
            />
          </div>
          {ramadan && !begun && (
            <p className="text-sm text-muted-foreground">
              {t("khatmaRamadanHint", { first: words.dayMonth(first), last: words.dayMonth(last) })}
            </p>
          )}
          {planned.khatma && (
            <p className="text-sm font-medium">
              {t("khatmaBy", {
                day: words.day(planned.khatma.end ?? end),
                pages: words.amountAfter(planned.khatma.rate, true),
              })}
            </p>
          )}
        </div>
      ) : (
        <div className="wird-card flex flex-col gap-2">
          <Stepper
            value={rate}
            unit={t("aDay", { amount: words.unit(rate, true) })}
            label={t("unit.pages")}
            min={1}
            max={604}
            onChange={setRate}
          />
          {expected !== null && (
            <p className="text-center text-sm text-muted-foreground">
              {t("khatmaExpected", { day: words.day(expected) })}
            </p>
          )}
        </div>
      )}
      <fieldset className="wird-card flex flex-col gap-2">
        <legend className="sr-only">{t("khatmaDays")}</legend>
        <p className="font-semibold" aria-hidden>
          {t("khatmaDays")}
        </p>
        <div className="wird-days">
          {weekOrder.map((weekday) => {
            const on = weekdays.includes(weekday);
            return (
              <button
                key={weekday}
                type="button"
                aria-label={words.weekday(weekday)}
                aria-pressed={on}
                // A khatma read on no day would never end: a pause says that better.
                disabled={on && weekdays.length === 1}
                onClick={() =>
                  setWeekdays(
                    on ? weekdays.filter((d) => d !== weekday) : [...weekdays, weekday].sort(),
                  )
                }
              >
                {words.initial(weekday)}
              </button>
            );
          })}
        </div>
      </fieldset>
      <div className="wird-card">
        <NumberField label={t("khatmaAt")} max={604} value={at} onChange={setAt} />
      </div>
      {going && (
        <End
          words={words}
          hint={t("endKhatmaHint")}
          end={() => save({ type: "end", kind: "khatma" })}
        />
      )}
      <div className="wird-foot">
        <button
          type="button"
          className="primary-btn wird-main flex-1"
          onClick={() => save(command)}
        >
          {t("save")}
        </button>
      </div>
    </div>
  );
}
