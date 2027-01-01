/**
 * «مؤقّت النوم» (native `listening/ListeningSheet.kt`, `Timers` and `TimerStatus`): the recitation stops after the
 * surah, or at the first complete ayah after 15, 30 or 60 minutes. The player keeps the deadline
 * (`Player.setTimer`); this file names it.
 *
 * While one runs, the button on the screen turns golden and reads «مؤقّت · ٢٤ د» or «مؤقّت · نهاية السورة», which a
 * screen reader hears in full words («مؤقّت النوم، يتبقى ٢٤ دقيقة»). While an excerpt is heard its end takes the
 * place of the surah's («نهاية التلاوة»). The sheet shows a ring with the minutes or
 * ayahs left, then the choices in two columns, «بدون مؤقّت» across both. Choosing the running timer again starts its
 * time over.
 */
import { useTranslations } from "next-intl";
import { useEffect, useState, useSyncExternalStore } from "react";
import { counted, formatNumber } from "@/lib/format";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import { everyWhileSeen } from "../visible-interval";
import { NamedChoice } from "./named-choice";
import { type Player, progressOf, type RecitationState } from "./player";

type Timer = RecitationState["timer"];
const presets = [15, 30, 60] as const;
/** The presets by length, the end of the surah after them, and none across the whole width. */
const choices = [...presets, "end", "off"] as const;
type Choice = (typeof choices)[number];
const presetNames = { 15: "timer15", 30: "timer30", 60: "timer60" } as const;

// The player keeps only the deadline; the length chosen for it is remembered here for the ring and the choice.
let chosen: { deadline: number; minutes: number } | undefined;

const minutesTo = (timer: number, now: number) => Math.max(0, Math.ceil((timer - now) / 60000));

/** The whole minutes left before [timer]. They are looked at every second, and drawn when they change. */
function useMinutesLeft(timer: Timer): number | undefined {
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    if (typeof timer !== "number") return;
    return everyWhileSeen(1000, () => {
      const at = Date.now();
      setNow((drawn) => (minutesTo(timer, drawn) === minutesTo(timer, at) ? drawn : at));
    });
  }, [timer]);
  return typeof timer === "number" ? minutesTo(timer, now) : undefined;
}

/** The length the running [timer] was set to. */
function lengthOf(timer: number, left: number) {
  if (chosen?.deadline === timer) return chosen.minutes;
  return presets.find((minutes) => left <= minutes) ?? 60;
}

/** What the timer button shows, short enough for its tile, and what a screen reader says in full words. */
export function useTimerLabel({ timer, excerpt }: Pick<RecitationState, "timer" | "excerpt">): {
  shown: string;
  spoken: string;
} {
  const t = useTranslations("ListeningUi");
  const minutes = useMinutesLeft(timer);
  if (timer === "off") return { shown: t("timerShort"), spoken: t("timer") };
  if (timer === "end")
    return excerpt
      ? { shown: t("timerExcerpt"), spoken: t("timerExcerptSpoken") }
      : { shown: t("timerSurah"), spoken: t("timerSurahSpoken") };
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
  const state = useSyncExternalStore(player.subscribe, player.snapshot);
  const { timer, surah, excerpt } = state;
  const minutes = useMinutesLeft(timer);
  const info = catalog.surahs[surah - 1];
  const { at, count } = progressOf(state, catalog);
  // An ayah that is repeated is still one ayah left.
  const left = excerpt
    ? new Set(excerpt.info.ayahs.slice(at).filter((ayah) => ayah !== state.ayah)).size
    : count - at;
  const ayahsLeft = t("left", counted(left));
  const length = typeof timer === "number" ? lengthOf(timer, minutes ?? 0) : undefined;
  const selected = length ?? timer;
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
    choice === "end"
      ? t(excerpt ? "timerExcerptEnd" : "timerEnd")
      : choice === "off"
        ? t("timerOff")
        : t(presetNames[choice]);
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
              fraction={timer === "end" ? (count - at) / count : (minutes ?? 0) / (length ?? 60)}
              label={
                timer === "end"
                  ? formatNumber(left)
                  : t("timerMinutesShort", { minutes: formatNumber(minutes ?? 0) })
              }
            />
            <div className="min-w-0 flex-1">
              <p className="font-semibold text-base">
                {timer === "end"
                  ? t(excerpt ? "timerExcerptDetail" : "timerEndDetail")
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
            <NamedChoice
              key={choice}
              label={label(choice)}
              note={detail(choice)}
              pressed={selected === choice}
              onClick={() => choose(choice)}
            />
          ))}
        </div>
      </div>
    </Sheet>
  );
}
