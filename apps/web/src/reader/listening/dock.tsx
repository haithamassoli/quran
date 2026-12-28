import {
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  LoaderCircle,
  Pause,
  Play,
  RotateCw,
  X,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import type { Catalog } from "../types";
import { heardVoice, type Player, progressOf } from "./player";
import { ReciterSheet } from "./reciter-sheet";
import "./dock.css";

export interface RecitationDockProps {
  player: Player;
  catalog: Catalog;
  /** Whether the reader turned away from the recited page, to offer the way back. */
  away: boolean;
  /** Opens the listening screen on the same recitation. */
  onOpenPlayer: () => void;
  /** Turns the reader to the ayah being recited. */
  onReturn: () => void;
  /** Stops the recitation and gives «استماع» back to the toolbar. */
  onEnd: () => void;
}

/**
 * The recitation docked in the mushaf (native ReaderListening.kt): one row floating above the bottom toolbar (between
 * the rails in a wide window), that stays at the foot while the bars hide. Its play button is the toolbar's «استماع»
 * come up into the row (listen-morph.ts), which is why the toolbar's own goes meanwhile. From the right:
 * ✕ «إنهاء التلاوة», the ayah over its reciter with ⌃ (the full player), the speed (the reciter and speed sheet), the
 * previous ayah, play or pause and the next ayah. Where the row is narrow, the ⌃ goes first and then the previous
 * ayah, so the ayah's number always shows (dock.css). Away from the recited page the ayah offers the way back instead.
 */
export function RecitationDock({
  player,
  catalog,
  away,
  onOpenPlayer,
  onReturn,
  onEnd,
}: RecitationDockProps) {
  const t = useTranslations("Recitation");
  const a = useTranslations("Audio");
  const state = useSyncExternalStore(player.subscribe, player.snapshot, player.snapshot);
  const [choosing, choose] = useState(false);
  const { surah, ayah, phase, speed } = state;
  const active = phase === "playing" || phase === "loading";
  const failed = phase === "error";
  const info = catalog.surahs[surah - 1];
  const { at, count } = progressOf(state, catalog);
  const reference = t("ayah", { surah: info?.name ?? "", ayah: formatNumber(ayah) });
  const pace = a("speedValue", { speed: formatNumber(speed) });
  const action = away ? t("return") : a("mode");
  const playLabel = active ? t("pause") : failed ? a("retry") : t("play");
  return (
    <div className="recitation-dock">
      <div className="dock-row">
        <button
          type="button"
          className="icon-btn plain"
          aria-label={t("end")}
          title={t("end")}
          onClick={onEnd}
        >
          <X />
        </button>
        <button
          type="button"
          className="dock-ayah"
          aria-label={`${reference}، ${action}`}
          title={action}
          onClick={away ? onReturn : onOpenPlayer}
        >
          <span className="flex min-w-0 items-center gap-1.5">
            {/* The name gives way before the ayah's number, which always shows. */}
            <span className="dock-reference">
              {a.rich("reference", {
                surah: info?.name ?? "",
                ayah: formatNumber(ayah),
                name: (chunks) => <span className="truncate">{chunks}</span>,
              })}
            </span>
            {!away && <ChevronUp className="dock-hint" aria-hidden="true" />}
          </span>
          <span
            className="dock-note"
            data-tint={away || failed ? "" : undefined}
            aria-live="polite"
          >
            {failed ? a("audioFailed") : away ? t("return") : heardVoice(state)?.name}
          </span>
        </button>
        <button
          type="button"
          className={`icon-btn dock-speed ${speed === 1 ? "" : "tonal"}`}
          aria-label={a("voiceValue", { speed: pace })}
          title={a("voice")}
          onClick={() => choose(true)}
        >
          {pace}
        </button>
        <button
          type="button"
          className="icon-btn dock-previous"
          aria-label={a("previous")}
          title={a("previous")}
          disabled={at <= 1}
          onClick={() => player.skip(-1)}
        >
          {/* Back, like the listening screen's: towards the start of the line, the right. */}
          <ChevronLeft className="rtl:rotate-180" />
        </button>
        <button
          type="button"
          className="main-btn dock-play"
          aria-label={playLabel}
          title={playLabel}
          onClick={active ? player.pause : player.play}
        >
          {phase === "loading" ? (
            <LoaderCircle className="animate-spin" aria-label={t("loading")} />
          ) : active ? (
            <Pause fill="currentColor" />
          ) : failed ? (
            <RotateCw />
          ) : (
            <Play fill="currentColor" />
          )}
        </button>
        <button
          type="button"
          className="icon-btn"
          aria-label={a("next")}
          title={a("next")}
          disabled={at >= count}
          onClick={() => player.skip(1)}
        >
          <ChevronRight className="rtl:rotate-180" />
        </button>
      </div>
      {choosing && <ReciterSheet player={player} onClose={() => choose(false)} />}
    </div>
  );
}
