import { useTranslations } from "next-intl";
import { useEffect, useState } from "react";
import { formatNumber } from "@/lib/format";
import { dailyPages } from "@/lib/quran";
import { StorageError } from "../navigation/common";
import { NumberField } from "./fields";
import { type Preferences, usePracticeSettings } from "./settings";

// Use local calendar dates, including across daylight saving transitions.
export function dayNumber() {
  const d = new Date();
  return Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 86400000;
}

/** The pages [plan] sets for [day], and which pages were already done that day. */
export function planOn(plan: NonNullable<Preferences["plan"]>, day: number) {
  return {
    sections: dailyPages(
      plan.start,
      plan.fresh,
      plan.near,
      plan.far,
      Math.max(0, day - plan.since),
    ),
    done: new Set(plan.day === day ? plan.done : []),
  };
}

export function Daily({
  page,
  weak,
  review,
  goTo,
}: {
  page: number;
  weak: number;
  review: () => void;
  goTo: (page: number) => void;
}) {
  const t = useTranslations("Training");
  const { plan, update } = usePracticeSettings();
  const [today, setToday] = useState(dayNumber);
  const [edit, setEdit] = useState(!plan);
  const [draft, setDraft] = useState(plan ?? { start: page, fresh: 2, near: 5, far: 10 });
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    const id = window.setInterval(() => setToday(dayNumber()), 30000);
    return () => clearInterval(id);
  }, []);
  const restart = !plan || draft.start !== plan.start || draft.fresh !== plan.fresh;
  if (edit || !plan)
    return (
      <div className="space-y-3">
        <p className="text-sm text-muted-foreground">{t("planHint")}</p>
        {(
          [
            ["start", 1, 604],
            ["fresh", 1, 10],
            ["near", 0, 20],
            ["far", 0, 30],
          ] as const
        ).map(([field, min, max]) => (
          <NumberField
            key={field}
            label={t(field)}
            min={min}
            max={max}
            value={draft[field]}
            onChange={(n) => setDraft({ ...draft, [field]: n })}
          />
        ))}
        {plan && restart && <p className="text-sm text-muted-foreground">{t("restart")}</p>}
        <button
          type="button"
          className="primary-btn w-full"
          onClick={() => {
            setFailed(
              !update({
                plan: {
                  ...draft,
                  since: restart ? today : plan.since,
                  day: today,
                  done: !restart && plan.day === today ? plan.done : [],
                },
              }),
            );
            setEdit(false);
          }}
        >
          {t("savePlan")}
        </button>
      </div>
    );
  const { sections, done } = planOn(plan, today);
  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <span className="text-muted-foreground">
          {t("day", { day: formatNumber(Math.max(0, today - plan.since) + 1) })}
        </span>
        <button className="pill" type="button" onClick={() => setEdit(true)}>
          {t("edit")}
        </button>
      </div>
      {failed && <StorageError />}
      {(["fresh", "near", "far"] as const).map((name) => {
        const pages = sections[name];
        return (
          pages.length > 0 && (
            <section key={name}>
              <h3 className="mb-1 font-medium">
                {t(name)} ·{" "}
                {t("progress", {
                  done: formatNumber(pages.filter((n) => done.has(n)).length),
                  total: formatNumber(pages.length),
                })}
              </h3>
              <div className="divide-y rounded-2xl bg-card px-3">
                {pages.map((n) => (
                  <div key={n} className="flex items-center">
                    <button
                      type="button"
                      className="min-h-11 flex-1 text-start"
                      onClick={() => goTo(n)}
                    >
                      {t("page", { page: formatNumber(n) })}
                    </button>
                    <label className="flex min-h-11 min-w-11 cursor-pointer items-center justify-center">
                      <input
                        type="checkbox"
                        className="size-5 accent-primary"
                        aria-label={t("completed", { page: formatNumber(n) })}
                        checked={done.has(n)}
                        onChange={(e) => {
                          if (e.target.checked) done.add(n);
                          else done.delete(n);
                          setFailed(!update({ plan: { ...plan, day: today, done: [...done] } }));
                        }}
                      />
                    </label>
                  </div>
                ))}
              </div>
            </section>
          )
        );
      })}
      {!sections.fresh.length && <p>{t("endPlan")}</p>}
      <button type="button" disabled={!weak} className="pill w-full" onClick={review}>
        {t("weakCount", { count: formatNumber(weak) })}
      </button>
    </div>
  );
}
