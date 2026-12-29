import { type ReactNode, useState } from "react";
import { formatNumber } from "@/lib/format";
import { Weekdays } from "../plan-days";
import { NumberField } from "../practice/fields";
import { Segmented } from "../segmented";
import type { Catalog } from "../types";
import type { Plan } from "./model";
import { Numbers, Rows } from "./parts";
import { useWords, type Words } from "./words";

const minutes = [10, 20, 40];
const cycles = [7, 10, 15, 30];
/** A line is a line of the mushaf, and a page has fifteen. */
const amounts = { none: 0, lines: 3, half: 8, page: 15 } as const;
type Amount = keyof typeof amounts;

/** A date or a lighter lesson can give an amount between the usual choices. Keep it visible when editing. */
export function LessonAmount({
  value,
  words: { t, n },
  allowNone,
  onChange,
}: {
  value: number;
  words: Words;
  allowNone?: boolean;
  onChange: (lines: number) => void;
}) {
  const [initial] = useState(value);
  const choices = (Object.keys(amounts) as Amount[])
    .filter((id) => allowNone || id !== "none")
    .map((id) => ({ value: String(amounts[id]), label: t(`amount.${id}`) }));
  if (!choices.some((option) => option.value === String(initial))) {
    choices.push({ value: String(initial), label: t("lines", n(initial)) });
    choices.sort((a, b) => Number(a.value) - Number(b.value));
  }
  return (
    <Segmented
      className="lesson-amount"
      label={t("newLines")}
      value={String(value)}
      choices={choices}
      onChange={(value) => onChange(Number(value))}
    />
  );
}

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
  const words = useWords(catalog);
  const { t, n } = words;
  const [other, setOther] = useState(!minutes.includes(plan.minutes));
  const set = (changes: Partial<Plan>) => onChange({ ...plan, ...changes });
  const maintains = plan.path === "maintain";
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
            value={plan.cycle ? "cycle" : "minutes"}
            choices={[
              { value: "cycle", label: t("byCycle") },
              { value: "minutes", label: t("byMinutes") },
            ]}
            onChange={(by) => set({ cycle: by === "cycle" ? 30 : null })}
          />
          {plan.cycle && (
            <Numbers
              label={t("cycleDays")}
              value={plan.cycle}
              choices={cycles}
              name={(days) => t("days", n(days))}
              onChange={(cycle) => set({ cycle })}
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
        <Weekdays
          days={plan.weekdays}
          initial={(day) => t(`weekday.${String(day) as "0"}`)}
          onChange={(weekdays) => set({ weekdays })}
        />
      </Field>
      {!maintains && (
        <Field title={t("newLines")} hint={t("newLinesHint")}>
          <LessonAmount
            words={words}
            value={plan.newLines}
            allowNone
            // Chosen again, it is not put off any more.
            onChange={(newLines) => set({ newLines, newFrom: null })}
          />
        </Field>
      )}
      {!maintains && plan.newLines > 0 && (
        <Field title={t("order")}>
          <Rows>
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
          </Rows>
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
