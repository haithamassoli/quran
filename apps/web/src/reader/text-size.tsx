import { Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import type { Preferences } from "./settings";
import { nearestStep, textSteps } from "./study/text-zoom";

/** Which text a size is of: the text mushaf and the tafsir each keep their own. */
export type TextScale = "textScale" | "tafsirScale";

/** The size of a text in steps, for a row of «العرض» and of Settings: its [title] over the size, then ＋ and −. */
export function TextSize({
  title,
  scale,
  preferences: { prefs, setValue },
}: {
  title: string;
  scale: TextScale;
  preferences: Preferences;
}) {
  const t = useTranslations("Reader");
  const size = nearestStep(prefs[scale]);
  const index = textSteps.indexOf(size);
  const step = (by: number) => {
    const next = textSteps[index + by];
    if (next) setValue(scale, next);
  };
  return (
    <>
      <span className="flex-1">
        {title}
        <small className="block text-muted-foreground" aria-live="polite">
          {t("textSizeValue", { percent: formatNumber(Math.round(size * 100)) })}
        </small>
      </span>
      <button
        type="button"
        className="icon-btn tonal"
        aria-label={t("textZoomIn")}
        title={t("textZoomIn")}
        disabled={index >= textSteps.length - 1}
        onClick={() => step(1)}
      >
        <Plus />
      </button>
      <button
        type="button"
        className="icon-btn tonal"
        aria-label={t("textZoomOut")}
        title={t("textZoomOut")}
        disabled={index <= 0}
        onClick={() => step(-1)}
      >
        <Minus />
      </button>
    </>
  );
}
