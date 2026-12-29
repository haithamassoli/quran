import { useTranslations } from "next-intl";
import { useId, useState } from "react";
import { formatNumber } from "@/lib/format";
import { Section } from "./hifz/parts";
import { dateNear, dayDate } from "./plan-days";
import { Sheet } from "./sheet";

/** The first portions the plan really asks for, which need not be on consecutive days. */
export function FirstDays({
  today,
  days,
}: {
  today: number;
  days: { day: number; place: string; amount?: string }[];
}) {
  const t = useTranslations("Hifz");
  if (!days.length) return null;
  return (
    <Section title={t("firstDays")}>
      <ol className="plan-rows">
        {days.map(({ day, place, amount }) => (
          <li
            key={day}
            className="flex flex-wrap items-center gap-x-3 gap-y-1 rounded-md bg-card px-4 py-3"
          >
            <span className="min-w-14 text-sm text-muted-foreground">
              {day === today
                ? t("today")
                : day === today + 1
                  ? t("tomorrow")
                  : day >= today + 7
                    ? dateNear(day, today)
                    : dayDate(day, { weekday: "long" })}
            </span>
            <span className="flex-1 basis-24 font-semibold">{place}</span>
            {amount && <span className="text-sm text-muted-foreground">{amount}</span>}
          </li>
        ))}
      </ol>
    </Section>
  );
}

interface Way {
  to: number;
  adopt: () => boolean;
}

/** Only the alternatives shared/core offers are shown. A fixed occasion can have just a raise, a passed date just a move. */
export function Adjust({
  title,
  note,
  today,
  rate,
  end,
  amount,
  raise,
  move,
}: {
  title: string;
  note: string;
  today: number;
  rate: number;
  end: number;
  amount: (rate: number) => string;
  raise?: Way | null;
  /** [rate]: what the later day leaves for a day, when it is not as much as before. */
  move?: (Way & { rate?: number }) | null;
}) {
  const t = useTranslations("Hifz");
  const name = useId();
  const [chosen, choose] = useState<"raise" | "move">();
  if (!raise && !move) return null;
  const ways: { kind: "raise" | "move"; from: string; to: string; detail: string }[] = [];
  if (raise)
    ways.push({
      kind: "raise",
      from: formatNumber(rate),
      to: amount(raise.to),
      detail: t("keepDate", { day: dateNear(end, today) }),
    });
  if (move)
    ways.push({
      kind: "move",
      // A year both days are in is said once.
      from: dateNear(end, move.to),
      to: dateNear(move.to, today),
      detail: t((move.rate ?? rate) === rate ? "keepAmount" : "newAmount", {
        amount: amount(move.rate ?? rate),
      }),
    });
  const selected = chosen === "raise" ? raise : move;
  return (
    <>
      <button
        type="button"
        className="pill tonal"
        aria-haspopup="dialog"
        onClick={() => choose(raise ? "raise" : "move")}
      >
        {t("adjust")}
      </button>
      {chosen && (
        <Sheet title={title} onClose={() => choose(undefined)}>
          <div className="@container space-y-3 p-4">
            <fieldset className="grid min-w-0 gap-2 @lg:has-[label+label]:grid-cols-2">
              <legend className="sr-only">{title}</legend>
              {ways.map(({ kind, from, to, detail }) => (
                <label key={kind} className="plan-way">
                  <input
                    type="radio"
                    name={name}
                    checked={chosen === kind}
                    onChange={() => choose(kind)}
                    className="size-5 shrink-0 accent-primary"
                  />
                  <span>
                    <span className="block font-semibold">{t(kind)}</span>
                    <span className="block text-lg font-bold">{t("change", { from, to })}</span>
                    <span className="block text-sm">{detail}</span>
                  </span>
                </label>
              ))}
            </fieldset>
            <p className="text-center text-sm text-muted-foreground">{note}</p>
            <button
              type="button"
              className="primary-btn min-h-14 w-full"
              disabled={!selected}
              onClick={() => {
                if (selected?.adopt()) choose(undefined);
              }}
            >
              {t("adopt")}
            </button>
          </div>
        </Sheet>
      )}
    </>
  );
}
