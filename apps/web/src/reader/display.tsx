import { Check, Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { ModeIcon } from "./chrome";
import { type Mode, modes as modeInfo, modeList } from "./modes";
import { OrnamentsChoice } from "./ornaments/choice";
import { Segmented } from "./segmented";
import type { Preferences } from "./settings";
import { Sheet } from "./sheet";
import { nearestStep, textSteps } from "./study/text-zoom";
import { ReaderSwitch } from "./switch";
import { ThemeChoice } from "./theme-choice";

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
  /**
   * The modes, above the display: the rails open the sheet from the mode's button, «القراءة والعرض». A mode chosen
   * here closes the sheet, as the menu of the top bar does.
   */
  modes?: { current: Mode; onChoose: (mode: Mode) => void };
}

/**
 * «العرض»: how the page looks and moves, one tap from the page instead of three (native `reader/DisplaySheet.kt`).
 * It writes the same preferences as Settings, and the page behind it follows at once. It stays short, so that the
 * page is in sight: «السمة» on one row that scrolls sideways, one background, that of the theme in effect, and what
 * does not change the look («إبقاء الشاشة مضاءة») or needs a word of explanation (the cream background) in Settings
 * alone. With [modes] it is «القراءة والعرض» of the rails: the modes, then the display, side by side on a phone on its
 * side (reader.css).
 */
export function DisplaySheet({ preferences, scale, scrolling, endScroll, onClose, modes }: Props) {
  const t = useTranslations("Reader");
  const rows = (
    <DisplayRows
      preferences={preferences}
      scale={scale}
      scrolling={scrolling}
      endScroll={endScroll}
    />
  );
  return (
    <Sheet title={t(modes ? "modeAndDisplay" : "display")} beside="left" onClose={onClose}>
      {modes ? (
        <div className="display-columns p-4">
          <section
            aria-labelledby="display-modes"
            className="grid grid-cols-1 content-start gap-0.5"
          >
            <h3 id="display-modes" className="display-heading">
              {t("mode")}
            </h3>
            {modeList.map((value) => {
              const { summary } = modeInfo[value];
              const chosen = value === modes.current;
              return (
                <button
                  key={value}
                  type="button"
                  className="display-row mode-row flex min-h-14 items-center gap-3 bg-card px-4 text-start"
                  aria-pressed={chosen}
                  // The summary describes the mode and stays out of its name, the name the mode has everywhere else.
                  aria-label={t(value)}
                  aria-describedby={summary ? `mode-summary-${value}` : undefined}
                  onClick={() => {
                    onClose();
                    if (!chosen) modes.onChoose(value);
                  }}
                >
                  <ModeIcon mode={value} className="size-5 shrink-0" />
                  <span className="flex-1">
                    {t(value)}
                    {summary && (
                      <small id={`mode-summary-${value}`} className="block text-muted-foreground">
                        {t(summary)}
                      </small>
                    )}
                  </span>
                  {chosen && <Check aria-hidden="true" className="size-5 shrink-0" />}
                </button>
              );
            })}
          </section>
          <section
            aria-labelledby="display-display"
            className="grid grid-cols-1 content-start gap-0.5"
          >
            <h3 id="display-display" className="display-heading">
              {t("display")}
            </h3>
            {rows}
          </section>
        </div>
      ) : (
        <div className="settings grid grid-cols-1 gap-0.5 p-4">{rows}</div>
      )}
    </Sheet>
  );
}

/** The display's own rows, alone in «العرض» or under the modes in «القراءة والعرض». */
function DisplayRows({
  preferences,
  scale,
  scrolling,
  endScroll,
}: Omit<Props, "onClose" | "modes">) {
  const t = useTranslations("Reader");
  const h = useTranslations("Header");
  const { resolvedTheme } = useTheme();
  const { prefs, toggle, setValue } = preferences;
  const size = scale && nearestStep(prefs[scale]);
  const index = size ? textSteps.indexOf(size) : -1;
  const step = (by: number) => {
    const next = textSteps[index + by];
    if (scale && next) setValue(scale, next);
  };
  return (
    <>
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
      ) : null}
      {/* The tafsir mode has one direction: its pages turn. */}
      {scale !== "tafsirScale" && (
        <Row column>
          <Legend>{t("direction")}</Legend>
          <Segmented
            label={t("direction")}
            value={prefs.vertical || (scrolling && !scale) ? "vertical" : "horizontal"}
            choices={[
              { value: "horizontal", label: t("horizontal") },
              { value: "vertical", label: t("verticalChoice") },
            ]}
            onChange={(choice) => {
              endScroll();
              if (prefs.vertical !== (choice === "vertical")) toggle("vertical");
            }}
          />
        </Row>
      )}
      <Row column>
        <Legend>{h("theme")}</Legend>
        <ThemeChoice />
      </Row>
      <Row column>
        <Legend>{t("ornaments")}</Legend>
        <OrnamentsChoice preferences={preferences} row />
      </Row>
      {resolvedTheme === "light" && (
        <Switch label={t("whitePage")} checked={prefs.white} onChange={() => toggle("white")} />
      )}
      {resolvedTheme === "dark" && (
        <Switch label={t("blackPage")} checked={prefs.black} onChange={() => toggle("black")} />
      )}
      {!scale && (
        <Switch label={t("topics")} checked={prefs.topics} onChange={() => toggle("topics")} />
      )}
    </>
  );
}

/**
 * One row of a segmented list: the rows join, and only the first and the last are fully rounded. A [column] row is
 * a group of choices named by its legend.
 */
function Row({ children, column }: { children: ReactNode; column?: boolean }) {
  const className = "display-row flex min-h-16 gap-3 bg-card px-4 py-3";
  return column ? (
    // A fieldset is as wide as its contents unless told otherwise: the row of themes scrolls inside it.
    <fieldset className={`${className} min-w-0 flex-col`}>{children}</fieldset>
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
      <ReaderSwitch checked={checked} onChange={onChange} />
    </label>
  );
}
