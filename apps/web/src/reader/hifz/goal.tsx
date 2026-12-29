import { useTranslations } from "next-intl";
import { useId, useState } from "react";
import { formatNumber } from "@/lib/format";
import { DayInput, dayDate, Weekdays } from "../plan-days";
import { FirstDays } from "../plan-preview";
import { RangeEnds } from "../plan-range";
import { NumberField } from "../practice/fields";
import { Segmented } from "../segmented";
import type { Aim, Goal, Plan } from "./model";
import { Section } from "./parts";
import { amounts } from "./plan";
import type { Hifz } from "./store";
import { type Bounds, boundsOf, planFor, scopeOf } from "./target";
import type { Words } from "./words";

const first = { surah: 67, juz: 30, pages: 1 };
const last = { surah: 114, juz: 30, pages: 604 };
const single = (of: Bounds["of"]) => ({ of, from: first[of], to: first[of] });
const choices = [amounts.lines, amounts.half, amounts.page] as number[];

function TargetRange({
  range,
  words,
  onChange,
}: {
  range: Bounds;
  words: Words;
  onChange: (next: Bounds) => void;
}) {
  const { t, surah } = words;
  const { of } = range;
  return (
    <Section title={t("screen.known")}>
      <div className="space-y-3 rounded-[1.25rem] bg-card p-4">
        <Segmented
          label={t("screen.known")}
          value={of}
          choices={(["surah", "juz", "pages"] as const).map((value) => ({
            value,
            label: t(`aimScope.${value}`),
          }))}
          onChange={(next) => onChange(single(next))}
        />
        <RangeEnds
          range={range}
          numbers={Array.from({ length: last[of] }, (_, i) => i + 1)}
          name={(number) =>
            of === "surah"
              ? surah(number)
              : of === "juz"
                ? t("juz", { number: formatNumber(number) })
                : formatNumber(number)
          }
          onChange={onChange}
        />
      </div>
    </Section>
  );
}

/** A date can give an amount between the usual choices. Keep it until the reader chooses another. */
function Amount({
  value,
  initial,
  words: { t, n },
  set,
}: {
  value: number;
  initial: number;
  words: Words;
  set: (value: number) => void;
}) {
  const options = choices.includes(initial) ? choices : [...choices, initial].sort((a, b) => a - b);
  return (
    <Segmented
      label={t("newLines")}
      value={String(value)}
      choices={options.map((lines) => ({
        value: String(lines),
        label:
          lines === amounts.half
            ? t("amount.half")
            : lines === amounts.page
              ? t("amount.page")
              : t("lines", n(lines)),
      }))}
      onChange={(value) => set(Number(value))}
    />
  );
}

export function AimPreview({
  plan,
  words,
  hifz: { book, today },
}: {
  plan: Plan;
  words: Words;
  hifz: Hifz;
}) {
  const { t, n, places, targetName } = words;
  const { days, target } = JSON.parse(book.aim(JSON.stringify(plan), today)) as Aim;
  if (!target) return null;
  const name = targetName(target.target.scope);
  return (
    <>
      <FirstDays
        today={today}
        days={days.map((day) => ({
          day: day.day,
          place: day.new.length ? places(day.new) : t("aimReview"),
          amount: plan.quiet
            ? undefined
            : day.lines
              ? t("lines", n(day.lines))
              : t("pages", n(day.review)),
        }))}
      />
      <div aria-live="polite" className="px-1">
        <p className="text-lg font-bold">
          {!target.pagesLeft
            ? t("goalKnown")
            : target.end !== null
              ? t("aimEnd", { name, day: dayDate(target.end, { day: "numeric", month: "long" }) })
              : t(plan.paused ? "paused" : "aimName", { name })}
        </p>
        {!plan.quiet && target.pagesLeft > 0 && (
          <p className="text-sm text-muted-foreground">
            {t("aimDaily", { amount: t("lines", n(plan.newLines)) })}
          </p>
        )}
      </div>
    </>
  );
}

/** The same draft from «هدفي» and from a ready target in «وردي». Only saving sends a command. */
export function GoalForm({
  words,
  hifz,
  start,
  done,
}: {
  words: Words;
  hifz: Hifz;
  start?: Plan;
  done: () => void;
}) {
  const { t, day } = words;
  const wird = useTranslations("Wird");
  const {
    book,
    today,
    record: { plan },
    send,
  } = hifz;
  const id = useId();
  const { goal, target, newLines, paused } = start ?? plan;
  const [kind, setKind] = useState<"memorize" | Goal["kind"]>(goal?.kind ?? "memorize");
  const [draft, setDraft] = useState<Goal>(
    goal ?? { kind: "exam", day: today + 30, firstPage: 1, lastPage: 604, nights: 29 },
  );
  const set = (changes: Partial<Goal>) => setDraft({ ...draft, ...changes });
  const [range, setRange] = useState(() => (target ? boundsOf(target.scope) : single("surah")));
  const [by, setBy] = useState<"rate" | "date">(target?.by != null ? "date" : "rate");
  const [end, setEnd] = useState(target?.by ?? today + 30);
  const [initial] = useState(newLines || amounts.lines);
  const [lines, setLines] = useState(initial);
  const [weekdays, setWeekdays] = useState((start ?? plan).weekdays);
  const memorizing = kind === "memorize";
  // A fixed occasion replaces a target, but changing an existing occasion keeps a postponed lesson postponed.
  const withoutTarget: Plan = plan.target ? JSON.parse(book.aimedPlan(null, plan.newLines)) : plan;
  const next = memorizing
    ? planFor(
        book,
        today,
        { scope: scopeOf(range), by: by === "date" ? end : null },
        lines,
        weekdays,
        paused,
      )
    : { ...withoutTarget, goal: { ...draft, kind } };
  function save(chosen: Plan) {
    if (send(JSON.parse(book.planning(JSON.stringify(chosen))))) done();
  }
  return (
    <div className="goal-form">
      <div className="min-w-0 space-y-4">
        <Segmented
          className="plan-tabs"
          label={t("goal")}
          value={kind}
          choices={(["memorize", "exam", "taraweeh"] as const).map((value) => ({
            value,
            label: t(`goalKind.${value}`),
          }))}
          onChange={setKind}
        />
        {memorizing ? (
          <>
            <TargetRange range={range} words={words} onChange={setRange} />
            <Section title={t("aimPlan")}>
              <div className="space-y-3 rounded-[1.25rem] bg-card p-4">
                <Segmented
                  label={t("aimPlan")}
                  value={by}
                  choices={[
                    { value: "rate", label: wird("khatmaByRate") },
                    { value: "date", label: wird("khatmaByDate") },
                  ]}
                  onChange={setBy}
                />
                {by === "rate" ? (
                  <Amount words={words} value={lines} initial={initial} set={setLines} />
                ) : (
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <label htmlFor={id}>{t("aimDate")}</label>
                    <DayInput id={id} required day={end} from={today} onChange={setEnd} />
                  </div>
                )}
                <fieldset className="min-w-0">
                  <legend className="mb-1.5 text-sm text-muted-foreground">{t("weekdays")}</legend>
                  <Weekdays
                    days={weekdays}
                    initial={(day) => t(`weekday.${String(day) as "0"}`)}
                    onChange={setWeekdays}
                  />
                </fieldset>
              </div>
            </Section>
          </>
        ) : (
          <div className="space-y-3 rounded-[1.25rem] bg-card p-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <label htmlFor={id}>
                {t(kind === "exam" ? "goalDay" : "goalNight")}
                {/* The field has the digits of the browser's own language. */}
                <span className="block text-sm text-muted-foreground">{day(draft.day, today)}</span>
              </label>
              <DayInput
                id={id}
                required
                day={draft.day}
                from={goal ? Math.min(goal.day, today) : today}
                onChange={(day) => set({ day })}
              />
            </div>
            <NumberField
              label={t("firstPage")}
              max={604}
              value={draft.firstPage}
              onChange={(firstPage) =>
                set({ firstPage, lastPage: Math.max(firstPage, draft.lastPage) })
              }
            />
            <NumberField
              label={t("lastPage")}
              min={draft.firstPage}
              max={604}
              value={draft.lastPage}
              onChange={(lastPage) => set({ lastPage })}
            />
            {kind === "taraweeh" && (
              <NumberField
                label={t("nights")}
                max={30}
                value={draft.nights}
                onChange={(nights) => set({ nights })}
              />
            )}
          </div>
        )}
      </div>
      <div className="min-w-0 space-y-3">
        {memorizing &&
          (next ? (
            <AimPreview words={words} hifz={hifz} plan={next} />
          ) : (
            <p role="status" className="px-1 text-muted-foreground">
              {t(paused ? "paused" : "aimShort")}
            </p>
          ))}
        <button
          type="button"
          className="primary-btn min-h-14 w-full"
          disabled={!next}
          onClick={() => next && save(next)}
        >
          {t("saveGoal")}
        </button>
        {!start && (goal || target) && (
          <button
            type="button"
            className="pill w-full"
            onClick={() => save({ ...withoutTarget, goal: null })}
          >
            {t("removeGoal")}
          </button>
        )}
      </div>
    </div>
  );
}
