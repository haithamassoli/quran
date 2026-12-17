import { Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import type { ReactNode } from "react";
import { THEME_OPTIONS } from "@/components/theme-provider";
import { formatNumber } from "@/lib/format";
import type { Preferences } from "./settings";
import { Sheet } from "./sheet";

/** The sizes a step of «تكبير النص» and «تصغير النص» goes through, as on Android and iOS. */
const textSteps = [0.8, 0.9, 1, 1.1, 1.25, 1.4, 1.6, 1.8, 2, 2.25, 2.5];

/** The step nearest [scale] by ratio, the way sizes are seen. */
function nearestStep(scale: number) {
  return textSteps.reduce((best, step) =>
    Math.abs(Math.log(scale / step)) < Math.abs(Math.log(scale / best)) ? step : best,
  );
}

interface Props {
  preferences: Preferences;
  /**
   * The preference of the text size on text pages, `undefined` on the mushaf: the tafsir mode and the text mushaf
   * have neither the direction nor the topics, but a size.
   */
  scale?: "textScale" | "tafsirScale";
  /** The automatic scroll runs: the pages are vertical whatever the preference says. */
  scrolling: boolean;
  /** Choosing a direction ends the automatic scroll first. */
  endScroll: () => void;
  onClose: () => void;
}

/**
 * «العرض»: how the page looks and moves, one tap from the page instead of three (native `reader/DisplaySheet.kt`).
 * It writes the same preferences as Settings, and the page behind it follows at once.
 */
export function DisplaySheet({ preferences, scale, scrolling, endScroll, onClose }: Props) {
  const t = useTranslations("Reader");
  const h = useTranslations("Header");
  const { theme, resolvedTheme, setTheme } = useTheme();
  const { prefs, toggle, setValue, failed } = preferences;
  const size = scale && nearestStep(prefs[scale]);
  const index = size ? textSteps.indexOf(size) : -1;
  const step = (by: number) => {
    const next = textSteps[index + by];
    if (scale && next) setValue(scale, next);
  };
  return (
    <Sheet title={t("display")} onClose={onClose}>
      <div className="settings grid gap-0.5 p-4">
        {scale && size ? (
          <Row>
            <span className="flex-1">
              {t("textSize")}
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
          </Row>
        ) : (
          <Row column>
            <Legend>{t("direction")}</Legend>
            <div className="segmented">
              {[false, true].map((vertical) => (
                <button
                  key={String(vertical)}
                  type="button"
                  aria-pressed={(prefs.vertical || scrolling) === vertical}
                  onClick={() => {
                    endScroll();
                    if (prefs.vertical !== vertical) toggle("vertical");
                  }}
                >
                  {t(vertical ? "verticalChoice" : "horizontal")}
                </button>
              ))}
            </div>
          </Row>
        )}
        <Row column>
          <Legend>{h("theme")}</Legend>
          <div className="segmented">
            {THEME_OPTIONS.map((value) => (
              <button
                type="button"
                key={value}
                aria-pressed={theme === value}
                onClick={() => setTheme(value)}
              >
                {h(`themeOptions.${value}`)}
              </button>
            ))}
          </div>
        </Row>
        {resolvedTheme === "dark" && (
          <Switch label={t("blackPage")} checked={prefs.black} onChange={() => toggle("black")} />
        )}
        {!scale && (
          <Switch label={t("topics")} checked={prefs.topics} onChange={() => toggle("topics")} />
        )}
        <Switch label={t("wake")} checked={prefs.wake} onChange={() => toggle("wake")} />
        {prefs.wake && failed && (
          <p role="alert" className="px-4 text-destructive text-sm">
            {t("wakeError")}
          </p>
        )}
      </div>
    </Sheet>
  );
}

/**
 * One row of a segmented list: the rows join, and only the first and the last are fully rounded. A [column] row is
 * a group of choices named by its legend.
 */
function Row({ children, column }: { children: ReactNode; column?: boolean }) {
  const className = "display-row flex min-h-16 gap-3 bg-card px-4 py-3";
  return column ? (
    <fieldset className={`${className} flex-col`}>{children}</fieldset>
  ) : (
    <div className={`${className} items-center`}>{children}</div>
  );
}

/** A legend drawn at the edge of its fieldset's border would leave the row: it is read, and a copy is shown. */
function Legend({ children }: { children: string }) {
  return (
    <>
      <legend className="sr-only">{children}</legend>
      <span aria-hidden="true">{children}</span>
    </>
  );
}

function Switch({
  label,
  checked,
  onChange,
}: {
  label: string;
  checked: boolean;
  onChange: () => void;
}) {
  return (
    <label className="display-row flex min-h-16 cursor-pointer items-center justify-between gap-4 bg-card px-4">
      {label}
      <input
        role="switch"
        aria-checked={checked}
        type="checkbox"
        checked={checked}
        onChange={onChange}
      />
    </label>
  );
}
