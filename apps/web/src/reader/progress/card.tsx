/**
 * «تقدّمي» at the top of Settings: how today stands, the days of this week and how far the khatma and the memorization
 * are, leading to the screen that shows them whole (screen.tsx). A split point of its own (features.ts): it brings the
 * records of «وردي» and «حفظي» with Zod and most of the Kotlin core, which Settings does without.
 */
import { BookOpenCheck, Check, type LucideIcon, Star } from "lucide-react";
import { useId } from "react";
import { formatNumber } from "@/lib/format";
import { progressBegun, progressDays } from "@/lib/quran";
import { type Hifz, useHifz } from "../hifz/store";
import { Chevron } from "../link-row";
import { weekOrder } from "../plan-days";
import { icons, mainOf, shareOf, wirdsOf } from "../wird/parts";
import { Ring } from "../wird/ring";
import { useWird, type Wird } from "../wird/store";
import type { ActiveDay } from "./model";
import { ProgressStart } from "./start";
import { khatmaUnderWay, type ProgressWords, useProgressWords } from "./words";
import "../wird/wird.css";

interface Standing {
  /** None for a pause: nothing is asked then, and an empty ring would look like a debt. */
  share?: number;
  /** What the ring counts, or [icon] in place of a zero, which in this font is a small dot. */
  count?: string;
  icon: LucideIcon;
  line: string;
}

/** Today's main wird, else today's portion of «حفظي»; nothing on a day with neither. */
function standing(
  { on, record }: Wird,
  { view }: Hifz,
  words: ProgressWords,
): Standing | undefined {
  const { t } = words.wird;
  const main = mainOf(on);
  // Before how the first of them stands: it may have been read during the pause.
  if (on.paused && wirdsOf(record).length > 0) return { icon: BookOpenCheck, line: t("paused") };
  if (main) {
    const { state, value, pages } = main;
    const amount =
      state === "rest"
        ? t("rest")
        : !value
          ? t("notBegun")
          : state === "open"
            ? words.wird.amount(value, pages)
            : words.wird.progress(main);
    return {
      share: shareOf(main),
      count: state === "done" || !value ? undefined : formatNumber(value),
      icon: state === "done" ? Check : icons[main.kind],
      // The first may be done with others left.
      line: on.done ? t("done") : `${words.wird.name(main)}: ${amount}`,
    };
  }
  const { paused, done, total, minutes, runs } = view.today;
  if (!view.started || !(paused || total)) return undefined;
  const finished = total > 0 && runs.every((run) => run.done);
  return {
    share: paused ? undefined : finished ? 1 : done / total,
    icon: finished ? Check : Star,
    line: paused
      ? words.hifz("paused")
      : finished
        ? t("hifzDone")
        : `${t("kind.hifz")}: ${
            minutes ? t("hifzLeft", { amount: words.wird.amount(minutes, false) }) : t("hifzOpen")
          }`,
  };
}

export function ProgressCard({ onOpen }: { onOpen: (way: "PROGRESS" | "WIRD") => void }) {
  const wird = useWird();
  const hifz = useHifz();
  const words = useProgressWords();
  const id = useId();
  const { t } = words;
  if (!progressBegun(wird.book, hifz.book)) return <ProgressStart onOpen={() => onOpen("WIRD")} />;
  const now = standing(wird, hifz, words);
  const days: ActiveDay[] = JSON.parse(progressDays(wird.book, hifz.book, 1, wird.today));
  const { known } = hifz.view.totals;
  const khatma = khatmaUnderWay(wird);
  const summary = [
    khatma && words.khatma(khatma),
    known > 0 && !hifz.record.plan.quiet && t("known", { pages: words.wird.amount(known, true) }),
  ].filter(Boolean);
  const Icon = now?.icon;
  return (
    <button
      type="button"
      className="progress-card"
      aria-label={t("title")}
      aria-describedby={id}
      onClick={() => onOpen("PROGRESS")}
    >
      <span className="flex items-center gap-3.5">
        {now?.share !== undefined && Icon && (
          <Ring share={now.share} size={60} stroke={6}>
            {now.count ? (
              <span className="text-xl leading-none font-bold">{now.count}</span>
            ) : (
              <Icon aria-hidden className="size-5" />
            )}
          </Ring>
        )}
        <span className="min-w-0 flex-1">
          <span className="block text-xl font-bold">{t("title")}</span>
          {now && <span className="block">{now.line}</span>}
        </span>
        <Chevron />
      </span>
      <span className="progress-week" aria-hidden>
        {weekOrder.map((weekday, i) => {
          const { day, level } = days[i] ?? {};
          return (
            <span key={weekday} data-today={day === wird.today ? "" : undefined}>
              <i data-level={level} data-later={level === undefined ? "" : undefined} />
              {words.wird.initial(weekday)}
            </span>
          );
        })}
      </span>
      {summary.length > 0 && <span className="progress-summary">{summary.join(" · ")}</span>}
      <span id={id} hidden>
        {[now?.line, ...summary].filter(Boolean).join("، ")}
      </span>
    </button>
  );
}
