import {
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  LoaderCircle,
  Pause,
  Play,
  Repeat,
  RotateCw,
  X,
} from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type RefObject,
  useEffect,
  useEffectEvent,
  useId,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { formatNumber } from "@/lib/format";
import { pointerDown } from "../pointers";
import type { Catalog } from "../types";
import { heardVoice, type Player, progressOf } from "./player";
import { reachOf } from "./repeat";
import { RepeatPanel } from "./repeat-panel";
import { RepeatProgress, useRepeatNotice, useRound } from "./repeat-progress";
import { SpeedSheet } from "./speed-sheet";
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
 * ✕ «إنهاء التلاوة», the ayah over its reciter with ⌃ (the full player), «التكرار والسرعة», the previous ayah, play or
 * pause and the next ayah. Where the row is narrow, the ⌃ goes first and then the previous ayah, so the ayah's number
 * always shows (dock.css). Away from the recited page the ayah offers the way back instead.
 *
 * «التكرار والسرعة» grows the dock upwards by its panel (repeat-panel.tsx), one surface with the row. While something is
 * repeated, how far it is takes the place of the ⌃. An excerpt is not repeated: its dock has the speed's own button.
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
  const r = useTranslations("Repeat");
  const state = useSyncExternalStore(player.subscribe, player.snapshot, player.snapshot);
  const [choosing, choose] = useState(false);
  const [opened, open] = useState(false);
  const dock = useRef<HTMLDivElement>(null);
  const trigger = useRef<HTMLButtonElement>(null);
  const panel = useRef<HTMLFieldSetElement>(null);
  const id = useId();
  const said = useRound();
  useRepeatNotice(player);
  const { surah, ayah, phase, speed, repeat } = state;
  const unfolded = opened && !state.excerpt;
  useLeave(unfolded, dock, (back) => {
    if (back) trigger.current?.focus({ preventScroll: true });
    open(false);
  });
  // Tab goes on from the panel's top, not from the row under it.
  useEffect(() => {
    if (unfolded) panel.current?.focus({ preventScroll: true });
  }, [unfolded]);
  const active = phase === "playing" || phase === "loading";
  const failed = phase === "error";
  const info = catalog.surahs[surah - 1];
  const { at } = progressOf(state, catalog);
  const [first, last] = reachOf(state, catalog);
  const reference = t("ayah", { surah: info?.name ?? "", ayah: formatNumber(ayah) });
  const pace = a("speedValue", { speed: formatNumber(speed) });
  const action = away ? t("return") : a("mode");
  const playLabel = active ? t("pause") : failed ? a("retry") : t("play");
  return (
    <div className="recitation-dock" ref={dock}>
      {!state.excerpt && (
        // It stays while it closes, out of reach.
        <div className="dock-panel" data-open={unfolded ? "" : undefined} inert={!unfolded}>
          <fieldset
            ref={panel}
            id={id}
            aria-label={r("open")}
            tabIndex={-1}
            className="dock-panel-room"
          >
            <RepeatPanel player={player} state={state} />
          </fieldset>
        </div>
      )}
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
          aria-label={[reference, repeat && said(repeat).spoken, action].filter(Boolean).join("، ")}
          title={action}
          onClick={away ? onReturn : onOpenPlayer}
        >
          {/* The name gives way before the ayah's number, which always shows. */}
          <span className="dock-reference">
            {a.rich("reference", {
              surah: info?.name ?? "",
              ayah: formatNumber(ayah),
              name: (chunks) => <span className="truncate">{chunks}</span>,
            })}
          </span>
          {repeat ? (
            <RepeatProgress repeat={repeat} />
          ) : (
            !away && <ChevronUp className="dock-hint" aria-hidden="true" />
          )}
          <span
            className="dock-note"
            data-tint={away || failed ? "" : undefined}
            aria-live="polite"
          >
            {failed ? a("audioFailed") : away ? t("return") : heardVoice(state)?.name}
          </span>
        </button>
        {state.excerpt ? (
          <button
            type="button"
            className={`icon-btn dock-speed ${speed === 1 ? "" : "tonal"}`}
            aria-label={a("speedNow", { speed: pace })}
            title={a("speed")}
            onClick={() => choose(true)}
          >
            {pace}
          </button>
        ) : (
          <button
            ref={trigger}
            type="button"
            className={`icon-btn dock-repeat ${repeat || unfolded ? "tonal" : ""}`}
            aria-label={r("open")}
            title={r("open")}
            aria-expanded={unfolded}
            aria-controls={id}
            onClick={() => open(!unfolded)}
          >
            <Repeat aria-hidden="true" />
          </button>
        )}
        <button
          type="button"
          className="icon-btn dock-previous"
          aria-label={a("previous")}
          title={a("previous")}
          disabled={at <= first}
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
          disabled={at >= last}
          onClick={() => player.skip(1)}
        >
          <ChevronRight className="rtl:rotate-180" />
        </button>
      </div>
      {choosing && <SpeedSheet player={player} onClose={() => choose(false)} />}
    </div>
  );
}

/**
 * Closes what is [open] in [within] with Escape, a press beside it or once the focus lands outside, as what the toolbar
 * opens closes (chrome.tsx `Scrim`): [close] is told whether the focus goes back to where it was opened from. The page
 * stays as light as it was, since what is chosen shows on it; the press that closes does nothing else there, while a
 * finger may still turn the page. What the panel opens in a dialog is not beside it, nor is a message with a button.
 */
function useLeave(
  open: boolean,
  within: RefObject<HTMLElement | null>,
  close: (back: boolean) => void,
) {
  const outside = (target: EventTarget | null) =>
    target instanceof Element &&
    !within.current?.contains(target) &&
    !target.closest("dialog, .notice");
  const onKey = useEffectEvent((e: KeyboardEvent) => {
    // A panel beside the page was there before this one, and closes after it.
    if (e.key !== "Escape" || e.defaultPrevented) return;
    if (document.querySelector("dialog[open]:not([data-free])")) return;
    // Before the reader's own Escape (reader.tsx), which skips a key taken already.
    e.preventDefault();
    close(true);
  });
  const onFocus = useEffectEvent((e: FocusEvent) => {
    // A press is told by its click.
    if (!pointerDown() && outside(e.target)) close(false);
  });
  const onClick = useEffectEvent((e: MouseEvent) => {
    if (!outside(e.target)) return;
    e.preventDefault();
    e.stopPropagation();
    close(true);
  });
  useEffect(() => {
    if (!open) return;
    document.addEventListener("keydown", onKey);
    document.addEventListener("focusin", onFocus);
    document.addEventListener("click", onClick, { capture: true });
    return () => {
      document.removeEventListener("keydown", onKey);
      document.removeEventListener("focusin", onFocus);
      document.removeEventListener("click", onClick, { capture: true });
    };
  }, [open]);
}
