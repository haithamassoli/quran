/**
 * The controls of the automatic scroll (native `reader/AutoScroll.kt` `AutoScrollBar`): one row at the foot of the
 * page for the whole session, so stopping never takes two taps. From the right: ✕ «إنهاء التمرير التلقائي», the
 * name «التمرير التلقائي», the pace between «أبطأ» and «أسرع», and the filled play button at the left end, squarer
 * while it scrolls. The reader places the row (`SessionRow`) between the rails or in place of the bottom toolbar;
 * `Continuous` in pages.tsx does the scrolling.
 *
 * Large text scrolls sideways between ✕ and the play button, which always stay in reach.
 */
import { Pause, Play, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import "./auto-scroll.css";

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
  const r = useTranslations("Reader");
  const toggle = t(paused ? "resume" : "pause");
  return (
    <div className="auto-scroll">
      <button
        type="button"
        className="icon-btn"
        aria-label={t("end")}
        title={t("end")}
        onClick={onEnd}
      >
        <X aria-hidden="true" />
      </button>
      <div className="auto-scroll-middle">
        <span className="auto-scroll-name">{r("autoScroll")}</span>
        <span className="auto-scroll-pace">
          <button
            type="button"
            className="auto-scroll-step"
            disabled={speed <= 0.5}
            onClick={onSlower}
          >
            {t("slower")}
          </button>
          <output className="auto-scroll-speed" aria-live="polite">
            {t("speed", { speed: formatNumber(speed) })}
          </output>
          <button
            type="button"
            className="auto-scroll-step"
            disabled={speed >= 3}
            onClick={onFaster}
          >
            {t("faster")}
          </button>
        </span>
      </div>
      <button
        type="button"
        className="main-btn auto-scroll-play"
        data-playing={paused ? undefined : ""}
        aria-label={toggle}
        title={toggle}
        onClick={paused ? onResume : onPause}
      >
        {paused ? (
          <Play aria-hidden="true" fill="currentColor" />
        ) : (
          <Pause aria-hidden="true" fill="currentColor" />
        )}
      </button>
    </div>
  );
}
