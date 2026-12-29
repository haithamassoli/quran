import { useTranslations } from "next-intl";
import { counted } from "@/lib/format";
import type { Plan } from "./hifz/model";
import { useHifz } from "./hifz/store";
import { LinkRow } from "./link-row";
import { portionOf } from "./wird/khatma";
import { wirdsOf } from "./wird/parts";
import { useWird, type Wird } from "./wird/store";
import { goalSummary, useWirdWords, type WirdWords } from "./wird/words";

/** «القراءة: ١٥ دقيقة في اليوم», the names of several, whose amounts would not fit, or that they are paused. */
export function wirdSummary({ record, khatma, on }: Wird, words: WirdWords) {
  const { t, amount } = words;
  const wirds = wirdsOf(record);
  const [only] = wirds;
  if (!only) return undefined;
  if (on.paused) return t("paused");
  if (wirds.length > 1) return wirds.map(words.name).join("، ");
  const name = words.name(only);
  if (only.kind !== "khatma") return `${name}: ${goalSummary(record, only, words)}`;
  // One that is finished asks nothing any more.
  if (!record.khatma || khatma?.finished !== null) return name;
  // In what it was planned: a juz a day is not the same pages every day.
  const { unit, count } = portionOf(record.khatma);
  const portion = unit === "pages" ? amount(count, true) : t(`portion.${unit}`, words.n(count));
  return `${name}: ${t("aDay", { amount: portion })}`;
}

/** «٣٠ دقيقة في اليوم، ٥ أيام في الأسبوع», the cycle of one that has it, or that it is paused. */
function usePlanSummary({ paused, cycle, minutes, weekdays }: Plan, words: WirdWords) {
  const t = useTranslations("Settings");
  const hifz = useTranslations("Hifz");
  const days = (count: number) => hifz("days", counted(count));
  if (paused) return hifz("paused");
  const plan = cycle
    ? t("hifzCycle", { days: days(cycle) })
    : words.t("aDay", { amount: words.amount(minutes, false) });
  // A plan for every day of the week does not say so.
  return weekdays.length === 7 ? plan : t("hifzDays", { plan, days: days(weekdays.length) });
}

/**
 * «خطتي», at the top of the section about memorization: the two plans of the reader, each with what it asks now. They
 * are changed where they are kept, in «وردي» and «حفظي», which the rows open.
 */
export function Plans({ onWird, onHifz }: { onWird: () => void; onHifz: () => void }) {
  const t = useTranslations();
  const words = useWirdWords();
  const wird = useWird();
  const { record, view } = useHifz();
  const plan = usePlanSummary(record.plan, words);
  return (
    <>
      <h3>{t("Settings.plan")}</h3>
      <div className="settings-group">
        <LinkRow
          setting="WIRD"
          title={t("Wird.title")}
          summary={wirdSummary(wird, words) ?? t("Settings.wirdStart")}
          onClick={onWird}
        />
        <LinkRow
          setting="HIFZ_PLAN"
          title={t("Settings.hifzPlan")}
          summary={view.started ? plan : t("Settings.hifzStart")}
          onClick={onHifz}
        />
      </div>
    </>
  );
}
