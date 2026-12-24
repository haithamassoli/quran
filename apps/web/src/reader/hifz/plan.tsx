import { type ReactNode, useId, useState } from "react";
import { formatNumber } from "@/lib/format";
import { NumberField } from "../practice/fields";
import { Segmented } from "../segmented";
import type { Catalog } from "../types";
import type { Goal, Path, Plan } from "./model";
import { useWords } from "./words";

const minutes = [10, 20, 40];
const cycles = [7, 10, 15, 30];
/** A line is a line of the mushaf, and a page has fifteen. */
const amounts = { none: 0, lines: 3, half: 8, page: 15 } as const;
type Amount = keyof typeof amounts;

/** Where a reader on [path] starts from. Everything in it can be changed on the same screen. */
export const planFor = (path: Path, plan: Plan): Plan => ({
  ...plan,
  path,
  minutes: path === "begin" ? 10 : 20,
  newLines: path === "begin" ? amounts.lines : path === "continue" ? amounts.half : 0,
  cycle: path === "maintain" ? 30 : null,
  paused: false,
  newFrom: null,
  adviceFrom: null,
});

function Field({ title, hint, children }: { title: string; hint?: string; children: ReactNode }) {
  return (
    <div className="hifz-field">
      <div>
        <p className="font-semibold">{title}</p>
        {hint && <p className="text-sm text-muted-foreground">{hint}</p>}
      </div>
      {children}
    </div>
  );
}

/** The time the reader has and what they memorize in it; the same fields when starting and in the settings. */
export function PlanFields({
  catalog,
  plan,
  onChange,
}: {
  catalog: Catalog;
  plan: Plan;
  onChange: (plan: Plan) => void;
}) {
  const { t, n, weekday } = useWords(catalog);
  const [other, setOther] = useState(!minutes.includes(plan.minutes));
  const set = (changes: Partial<Plan>) => onChange({ ...plan, ...changes });
  const maintains = plan.path === "maintain";
  const amount = (Object.keys(amounts) as Amount[]).find((id) => amounts[id] === plan.newLines);
  const orders = ["start", "from", "backward"] as const;
  const [order, setOrder] = useState<(typeof orders)[number]>(
    plan.order === "backward" ? "backward" : plan.start > 1 ? "from" : "start",
  );
  return (
    <>
      {maintains && (
        <Field title={t("cycle")} hint={t(plan.cycle ? "cycleHint" : "minutesHint")}>
          <Segmented
            label={t("cycle")}
            className="hifz-tabs"
            value={plan.cycle ? "cycle" : "minutes"}
            choices={[
              { value: "cycle", label: t("byCycle") },
              { value: "minutes", label: t("byMinutes") },
            ]}
            onChange={(by) => set({ cycle: by === "cycle" ? 30 : null })}
          />
          {plan.cycle && (
            <Segmented
              label={t("cycleDays")}
              value={String(plan.cycle)}
              choices={cycles.map((days) => ({
                value: String(days),
                label: t("days", n(days)),
              }))}
              onChange={(days) => set({ cycle: Number(days) })}
            />
          )}
        </Field>
      )}
      {!plan.cycle && (
        <Field title={t("minutes")} hint={maintains ? undefined : t("minutesHint")}>
          <Segmented
            label={t("minutes")}
            value={other ? "other" : String(plan.minutes)}
            choices={[
              ...minutes.map((value) => ({ value: String(value), label: formatNumber(value) })),
              { value: "other", label: t("other") },
            ]}
            onChange={(value) => {
              setOther(value === "other");
              if (value !== "other") set({ minutes: Number(value) });
            }}
          />
          {other && (
            <NumberField
              label={t("minutesADay")}
              min={5}
              max={180}
              value={plan.minutes}
              onChange={(value) => set({ minutes: value })}
            />
          )}
        </Field>
      )}
      <Field title={t("weekdays")}>
        <div className="hifz-days">
          {Array.from({ length: 7 }, (_, day) => {
            const on = plan.weekdays.includes(day);
            return (
              <button
                key={weekday(day)}
                type="button"
                aria-label={weekday(day)}
                aria-pressed={on}
                // A plan without a day would never have a portion: pausing says that better.
                disabled={on && plan.weekdays.length === 1}
                onClick={() =>
                  set({
                    weekdays: on
                      ? plan.weekdays.filter((d) => d !== day)
                      : [...plan.weekdays, day].sort(),
                  })
                }
              >
                {t(`weekday.${String(day) as "0"}`)}
              </button>
            );
          })}
        </div>
      </Field>
      {!maintains && (
        <Field title={t("newLines")} hint={t("newLinesHint")}>
          <Segmented
            label={t("newLines")}
            value={amount}
            choices={(Object.keys(amounts) as Amount[]).map((value) => ({
              value,
              label: t(`amount.${value}`),
            }))}
            // Chosen again, it is not put off any more.
            onChange={(value) => set({ newLines: amounts[value], newFrom: null })}
          />
        </Field>
      )}
      {!maintains && plan.newLines > 0 && (
        <Field title={t("order")}>
          <div className="hifz-rows">
            {orders.map((value) => (
              <label key={value} className="hifz-row cursor-pointer">
                <input
                  type="radio"
                  name="order"
                  className="size-5 shrink-0 accent-primary"
                  checked={order === value}
                  onChange={() => {
                    setOrder(value);
                    set({ order: value === "backward" ? "backward" : "forward", start: 1 });
                  }}
                />
                {t(`orders.${value}`)}
              </label>
            ))}
          </div>
          {order === "from" && (
            <NumberField
              label={t("startPage")}
              max={604}
              value={plan.start}
              onChange={(start) => set({ start })}
            />
          )}
        </Field>
      )}
    </>
  );
}

const isoDay = (day: number) => new Date(day * 86400000).toISOString().slice(0, 10);

/** «هدف»: a test on some pages by a day, or the nights that recite them. */
export function GoalForm({
  catalog,
  goal,
  today,
  save,
}: {
  catalog: Catalog;
  goal: Goal | null;
  today: number;
  save: (goal: Goal | null) => void;
}) {
  const { t, day } = useWords(catalog);
  const id = useId();
  const [draft, setDraft] = useState<Goal>(
    goal ?? { kind: "exam", day: today + 30, firstPage: 1, lastPage: 604, nights: 29 },
  );
  const set = (changes: Partial<Goal>) => setDraft({ ...draft, ...changes });
  return (
    <>
      <div className="hifz-field">
        <Segmented
          label={t("goal")}
          className="hifz-tabs"
          value={draft.kind}
          choices={(["exam", "taraweeh"] as const).map((value) => ({
            value,
            label: t(`goalKind.${value}`),
          }))}
          onChange={(kind) => set({ kind })}
        />
        <div className="flex items-center justify-between gap-2">
          <label htmlFor={id}>
            {t(draft.kind === "exam" ? "goalDay" : "goalNight")}
            {/* The field has the digits of the browser's own language. */}
            <span className="block text-sm text-muted-foreground">{day(draft.day, today)}</span>
          </label>
          <input
            id={id}
            type="date"
            required
            className="hifz-date"
            min={isoDay(goal ? Math.min(goal.day, today) : today)}
            value={isoDay(draft.day)}
            onChange={(e) => {
              // An emptied field keeps the day it had.
              const at = Date.parse(e.target.value);
              if (!Number.isNaN(at)) set({ day: at / 86400000 });
            }}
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
        {draft.kind === "taraweeh" && (
          <NumberField
            label={t("nights")}
            max={30}
            value={draft.nights}
            onChange={(nights) => set({ nights })}
          />
        )}
      </div>
      <button type="button" className="primary-btn hifz-main w-full" onClick={() => save(draft)}>
        {t("saveGoal")}
      </button>
      {goal && (
        <button type="button" className="pill hifz-main w-full" onClick={() => save(null)}>
          {t("removeGoal")}
        </button>
      )}
    </>
  );
}
