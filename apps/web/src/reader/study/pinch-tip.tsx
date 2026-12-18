import { useTranslations } from "next-intl";
import { type CSSProperties, useEffect, useState } from "react";
import { TipCard, type TipState, useTip } from "../tip";

/**
 * The tip that teaches how to size the text, once per mode (native `designsystem/components/PinchTip.kt`): two
 * fingertips that part and meet on the tip card's circle (tip.tsx). It leaves when closed or once the reader has
 * resized the text, however it was resized; either way `reader-tip-<mode>` remembers it. A mouse-only device is told
 * the Ctrl (⌘ on a Mac) and wheel equivalent. The fingertips rest under reduced motion.
 */
export function usePinchTip(mode: "text" | "tafsir", enabled: boolean, scale: number) {
  const key = `reader-tip-${mode}`;
  const tip = useTip(key, enabled);
  const { dismiss } = tip;
  // A size set in «العرض» is a first resize too.
  const [initial] = useState(scale);
  useEffect(() => {
    if (scale !== initial) dismiss();
  }, [scale, initial, dismiss]);
  return tip;
}

export function PinchTip({ state, onClose }: { state: TipState; onClose: () => void }) {
  const t = useTranslations("TextMushaf");
  const [mouse, setMouse] = useState<string>();
  useEffect(() => {
    if (!matchMedia("(any-pointer: coarse)").matches)
      setMouse(/Mac|iPhone|iPad/.test(navigator.platform) ? "⌘" : "Ctrl");
  }, []);
  return (
    <TipCard
      state={state}
      onClose={onClose}
      icon={
        <svg viewBox="-15 -15 30 30" width="30" height="30" aria-hidden="true">
          {[1, -1].map((sign) => (
            <g key={sign} className="pinch-finger" style={{ "--sign": sign } as CSSProperties}>
              <line x1="0" y1="0" x2={-3.4 * sign} y2={3.4 * sign} />
              <circle r="3.2" />
            </g>
          ))}
        </svg>
      }
    >
      {mouse ? t("tipBodyMouse", { key: mouse }) : t("tipBody")}
    </TipCard>
  );
}
