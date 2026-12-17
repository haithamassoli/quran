/**
 * «مؤقّت النوم» (native `listening/ListeningSheet.kt`, `Timers` and `TimerStatus`): the recitation stops after the
 * surah, or at the first complete ayah after 15, 30 or 60 minutes. The player keeps the deadline
 * (`Player.setTimer`); this file names it.
 *
 * While one runs, the button on the screen turns golden and reads «مؤقّت · ٢٤ د» or «مؤقّت · نهاية السورة», which a
 * screen reader hears in full words («مؤقّت النوم، يتبقى ٢٤ دقيقة»). The sheet shows a ring with the minutes or
 * ayahs left, then the choices in two columns, «بدون مؤقّت» across both. Choosing the running timer again starts its
 * time over.
 */
import { useTranslations } from "next-intl";
import { useEffect, useId, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import type { Player } from "./player";

type Timer = ReturnType<Player["snapshot"]>["timer"];
const presets = [15, 30, 60] as const;
type Choice = (typeof presets)[number] | "end" | "off";
/** The presets by length, the end of the surah after them, and none across the whole width. */
const choices: readonly Choice[] = [15, 30, 60, "end", "off"];
const presetNames = { 15: "timer15", 30: "timer30", 60: "timer60" } as const;

// The player keeps only the deadline; the length chosen for it is remembered here for the ring and the choice.
let chosen: { deadline: number; minutes: number } | undefined;

/** The whole minutes left before [timer], counted again every second while one with minutes runs. */
function useMinutesLeft(timer: Timer): number | undefined {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    if (typeof timer !== "number") return;
    setNow(Date.now());
    const interval = window.setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(interval);
  }, [timer]);
  return typeof timer === "number" ? Math.max(0, Math.ceil((timer - now) / 60000)) : undefined;
}

/** The length the running [timer] was set to. */
function lengthOf(timer: number, left: number) {
  if (chosen?.deadline === timer) return chosen.minutes;
  return presets.find((minutes) => left <= minutes) ?? 60;
}

/** What the timer button shows, short enough for its tile, and what a screen reader says in full words. */
export function useTimerLabel(timer: Timer): { shown: string; spoken: string } {
  const t = useTranslations("ListeningUi");
  const minutes = useMinutesLeft(timer);
  if (timer === "off") return { shown: t("timer"), spoken: t("timer") };
  if (timer === "end") return { shown: t("timerSurah"), spoken: t("timerSurahSpoken") };
  if (!minutes) return { shown: t("timerEnding"), spoken: t("timerEndingSpoken") };
  const formatted = formatNumber(minutes);
  return {
    shown: t("timerRunning", { minutes: formatted }),
    spoken: t("timerLeft", { count: minutes, formatted }),
  };
}

function Ring({ fraction, label }: { fraction: number; label: string }) {
  const circumference = 2 * Math.PI * 36;
  return (
    <div className="listen-ring" aria-hidden="true">
      <svg viewBox="0 0 84 84" aria-hidden="true">
        <circle cx="42" cy="42" r="36" className="listen-ring-track" />
        <circle
          cx="42"
          cy="42"
          r="36"
          className="listen-ring-progress"
          strokeDasharray={circumference}
          strokeDashoffset={circumference * (1 - Math.min(1, Math.max(0, fraction)))}
        />
      </svg>
      <span>{label}</span>
    </div>
  );
}

export function TimerSheet({
  player,
  catalog,
  onClose,
}: {
  player: Player;
  catalog: Catalog;
  onClose: () => void;
}) {
  const t = useTranslations("ListeningUi");
  const note = useId();
  const { timer, surah, ayah } = useSyncExternalStore(player.subscribe, player.snapshot);
  const minutes = useMinutesLeft(timer);
  const info = catalog.surahs[surah - 1];
  const count = info?.count ?? 1;
  const left = Math.max(0, count - ayah);
  const ayahsLeft = t("left", { count: left, formatted: formatNumber(left) });
  const length = typeof timer === "number" ? lengthOf(timer, minutes ?? 0) : undefined;
  const selected: Choice = typeof timer === "number" ? (length as Choice) : timer;
  const choose = (choice: Choice) => {
    if (typeof choice === "number") {
      const deadline = Date.now() + choice * 60000;
      chosen = { deadline, minutes: choice };
      player.setTimer(deadline);
    } else {
      player.setTimer(choice);
    }
    onClose();
  };
  const label = (choice: Choice) =>
    choice === "end" ? t("timerEnd") : choice === "off" ? t("timerOff") : t(presetNames[choice]);
  const detail = (choice: Choice) =>
    choice === "end"
      ? `${info?.name ?? ""} · ${ayahsLeft}`
      : choice === "off"
        ? t("timerContinues")
        : t("timerMinutes", { minutes: formatNumber(choice) });
  return (
    <Sheet title={t("timer")} onClose={onClose}>
      <div className="flex flex-col gap-4 p-4">
        {timer === "off" ? (
          <p className="text-sm">{t("timerDetail")}</p>
        ) : (
          <div className="listen-status">
            <Ring
              fraction={timer === "end" ? left / count : (minutes ?? 0) / (length ?? 60)}
              label={
                timer === "end"
                  ? formatNumber(left)
                  : t("timerMinutesShort", { minutes: formatNumber(minutes ?? 0) })
              }
            />
            <div className="min-w-0 flex-1">
              <p className="font-semibold text-base">
                {timer === "end"
                  ? t("timerEndDetail")
                  : minutes
                    ? t("timerRemaining", { minutes: formatNumber(minutes) })
                    : t("timerFinishing")}
              </p>
              <p className="text-muted-foreground text-sm">
                {timer === "end" ? ayahsLeft : t("timerDetail")}
              </p>
            </div>
          </div>
        )}
        <div className="listen-choices">
          {choices.map((choice) => (
            <button
              key={choice}
              type="button"
              className="listen-choice"
              aria-pressed={selected === choice}
              aria-label={label(choice)}
              aria-describedby={`${note}-${choice}`}
              onClick={() => choose(choice)}
            >
              <span className="font-semibold text-base">{label(choice)}</span>
              <span id={`${note}-${choice}`} className="listen-choice-note text-xs">
                {detail(choice)}
              </span>
            </button>
          ))}
        </div>
      </div>
    </Sheet>
  );
}
