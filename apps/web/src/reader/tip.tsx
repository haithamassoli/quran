import { X } from "lucide-react";
import {
  type ReactNode,
  useCallback,
  useEffect,
  useId,
  useState,
  useSyncExternalStore,
} from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { recall, remember } from "./settings";
import "./tip.css";

/**
 * A tip shown once (native `designsystem/components/PinchTip.kt`, whose card the reader's tips share): an icon on a
 * tonal circle, «تلميح» and a sentence, and a close button. It arrives a moment after what it explains, settling down
 * from the top bar, and leaves upwards. The text pages' pinch tip (study/pinch-tip.tsx) and the reader's study tip
 * (reader.tsx) are two of them, each remembered under a key of its own.
 */
export type TipState = "hidden" | "shown" | "leaving";

/**
 * The tips dismissed in this visit. A browser that refuses to store (private browsing, a full disk) would otherwise
 * bring a closed tip back the next time a sheet over the page closes.
 */
const dismissed = new Set<string>();
const learned = (key: string) => dismissed.has(key) || Boolean(recall(key));
const watchers = new Set<() => void>();
function watch(change: () => void) {
  watchers.add(change);
  return () => watchers.delete(change);
}
/** Whether the tip remembered as [key] is over with, for a tip that waits for it to go first. */
export const useLearned = (key: string) =>
  useSyncExternalStore(
    watch,
    () => learned(key),
    () => false,
  );

/**
 * The state of the tip remembered as [key]: shown a moment after [enabled] turns true, as long as it was never
 * dismissed, and away again while [enabled] is false. [dismiss] sends it away for good, the close button or what the
 * tip teaches having been done.
 */
export function useTip(key: string, enabled: boolean) {
  const [state, setState] = useState<TipState>("hidden");
  useEffect(() => {
    if (!enabled) {
      setState((now) => (now === "shown" ? "leaving" : now));
      return;
    }
    if (learned(key)) return;
    // Long enough to see the page first, short enough that the tip still belongs to what was just opened.
    const timer = setTimeout(() => {
      if (!learned(key)) setState("shown");
    }, 700);
    return () => clearTimeout(timer);
  }, [key, enabled]);
  useEffect(() => {
    if (state !== "leaving") return;
    const timer = setTimeout(() => setState("hidden"), 220);
    return () => clearTimeout(timer);
  }, [state]);
  // Stable, so that an effect can dismiss the tip once what it teaches was done (study/pinch-tip.tsx).
  const dismiss = useCallback(() => {
    dismissed.add(key);
    remember(key, "1");
    for (const change of watchers) change();
    setState((now) => (now === "shown" ? "leaving" : now));
  }, [key]);
  return { state, dismiss };
}

/** Whether the device has a touch screen, read once it is mounted: the server cannot know. */
export function useCoarsePointer() {
  const [coarse, setCoarse] = useState<boolean>();
  useEffect(() => setCoarse(matchMedia("(any-pointer: coarse)").matches), []);
  return coarse;
}

export function TipCard({
  state,
  onClose,
  icon,
  children,
}: {
  state: TipState;
  onClose: () => void;
  /** Drawn on the tonal circle; decorative. */
  icon: ReactNode;
  /** The sentence. */
  children: ReactNode;
}) {
  const t = useFirstTranslations("Reader");
  const id = useId();
  // The live region stays mounted, so that screen readers hear the card when it arrives in it.
  return (
    <div role="status">
      {state !== "hidden" && (
        <aside
          className="tip-card"
          aria-labelledby={id}
          data-leaving={state === "leaving" ? "" : undefined}
        >
          <span className="tip-card-icon" aria-hidden="true">
            {icon}
          </span>
          <div className="min-w-0 flex-1">
            <p id={id} className="font-semibold">
              {t("tipTitle")}
            </p>
            <p className="text-sm text-muted-foreground">{children}</p>
          </div>
          <button
            type="button"
            className="icon-btn plain size-12 min-h-12 shrink-0 text-muted-foreground"
            aria-label={t("tipClose")}
            title={t("tipClose")}
            onClick={onClose}
          >
            <X aria-hidden="true" />
          </button>
        </aside>
      )}
    </div>
  );
}
