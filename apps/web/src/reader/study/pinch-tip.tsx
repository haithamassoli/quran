import { X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type CSSProperties, useEffect, useState } from "react";
import { recall, remember } from "../settings";

/**
 * The tip that teaches how to size the text, once per mode (native `designsystem/components/PinchTip.kt`): two
 * fingertips that part and meet on a tonal circle, «تلميح» and the sentence, and a close button. It arrives a moment
 * after the page, settling down from the top bar, and leaves upwards when closed or once the reader has resized
 * the text, however it was resized; either way `reader-tip-<mode>` remembers it. A mouse-only device is told the Ctrl (⌘ on a Mac) and wheel
 * equivalent. Screen readers hear it as it arrives; the fingertips rest under reduced motion.
 */
export function usePinchTip(mode: "text" | "tafsir", enabled: boolean, scale: number) {
  const key = `reader-tip-${mode}`;
  const [state, setState] = useState<"hidden" | "shown" | "leaving">("hidden");
  // A size set in «العرض» is a first resize too.
  const [initial] = useState(scale);
  useEffect(() => {
    if (scale === initial) return;
    remember(key, "1");
    setState((now) => (now === "shown" ? "leaving" : now));
  }, [scale, initial, key]);
  useEffect(() => {
    if (!enabled || recall(key)) return;
    // Long enough to see the page first, short enough that the tip still belongs to entering the mode.
    const timer = setTimeout(() => {
      if (!recall(key)) setState("shown");
    }, 700);
    return () => clearTimeout(timer);
  }, [key, enabled]);
  useEffect(() => {
    if (state !== "leaving") return;
    const timer = setTimeout(() => setState("hidden"), 220);
    return () => clearTimeout(timer);
  }, [state]);
  function dismiss() {
    remember(key, "1");
    setState((now) => (now === "shown" ? "leaving" : now));
  }
  return { state, dismiss };
}

export function PinchTip({
  state,
  onClose,
}: {
  state: "hidden" | "shown" | "leaving";
  onClose: () => void;
}) {
  const t = useTranslations("TextMushaf");
  const [mouse, setMouse] = useState<string>();
  useEffect(() => {
    if (!matchMedia("(any-pointer: coarse)").matches)
      setMouse(/Mac|iPhone|iPad/.test(navigator.platform) ? "⌘" : "Ctrl");
  }, []);
  // The live region stays mounted, so that screen readers hear the card when it arrives in it.
  return (
    <div role="status">
      {state !== "hidden" && (
        <aside
          className="pinch-tip"
          aria-labelledby="pinch-tip-title"
          data-leaving={state === "leaving" ? "" : undefined}
        >
          <span className="pinch-tip-icon" aria-hidden="true">
            <svg viewBox="-15 -15 30 30" width="30" height="30" aria-hidden="true">
              {[1, -1].map((sign) => (
                <g key={sign} className="pinch-finger" style={{ "--sign": sign } as CSSProperties}>
                  <line x1="0" y1="0" x2={-3.4 * sign} y2={3.4 * sign} />
                  <circle r="3.2" />
                </g>
              ))}
            </svg>
          </span>
          <div className="min-w-0 flex-1">
            <p id="pinch-tip-title" className="font-semibold">
              {t("tipTitle")}
            </p>
            <p className="text-sm text-muted-foreground">
              {mouse ? t("tipBodyMouse", { key: mouse }) : t("tipBody")}
            </p>
          </div>
          <button
            type="button"
            className="icon-btn plain shrink-0 text-muted-foreground"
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
