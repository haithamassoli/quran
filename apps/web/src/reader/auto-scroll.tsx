import { Minus, Pause, Play, Plus, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";

export interface AutoScrollBarProps {
  /** Pages a minute, 0.5 to 3 (the `autoSpeed` preference). */
  speed: number;
  paused: boolean;
  onSlower: () => void;
  onFaster: () => void;
  onPause: () => void;
  onResume: () => void;
  /** Ends the scroll; the reader returns to its own direction on the page reached. */
  onEnd: () => void;
}

/**
 * The controls of the automatic scroll, one row at the foot of the page that stays while the bars hide. The reader
 * places it (`.reader-session`) between the rails or in place of the bottom toolbar.
 */
export function AutoScrollBar({
  speed,
  paused,
  onSlower,
  onFaster,
  onPause,
  onResume,
  onEnd,
}: AutoScrollBarProps) {
  const t = useTranslations("AutoScroll");
  return (
    <div className="flex items-center gap-1 px-1">
      <button
        type="button"
        className="icon-btn"
        aria-label={t("end")}
        title={t("end")}
        onClick={onEnd}
      >
        <X />
      </button>
      <span className="flex-1" />
      <button
        type="button"
        className="icon-btn"
        aria-label={t("slower")}
        title={t("slower")}
        disabled={speed <= 0.5}
        onClick={onSlower}
      >
        <Minus />
      </button>
      <span className="min-w-12 text-center font-medium tabular-nums">
        {t("speed", { speed: formatNumber(speed) })}
      </span>
      <button
        type="button"
        className="icon-btn"
        aria-label={t("faster")}
        title={t("faster")}
        disabled={speed >= 3}
        onClick={onFaster}
      >
        <Plus />
      </button>
      <span className="flex-1" />
      <button
        type="button"
        className="main-btn"
        aria-label={t(paused ? "resume" : "pause")}
        title={t(paused ? "resume" : "pause")}
        onClick={paused ? onResume : onPause}
      >
        {paused ? <Play fill="currentColor" /> : <Pause fill="currentColor" />}
      </button>
    </div>
  );
}
