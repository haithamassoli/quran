import { Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { OrnamentsChoice } from "./ornaments/choice";
import { Segmented } from "./segmented";
import type { Preferences } from "./settings";
import { Sheet } from "./sheet";
import { SimilarScope } from "./similar/scope";
import { nearestStep, textSteps } from "./study/text-zoom";
import { ReaderSwitch } from "./switch";
import { ThemeChoice } from "./theme-choice";

interface Props {
  preferences: Preferences;
  /**
   * The preference of the text size on text pages, `undefined` on the mushaf: the tafsir mode and the text mushaf
   * have no topics, but a size, and the tafsir mode has neither the direction nor the lines under similar passages.
   */
  scale?: "textScale" | "tafsirScale";
  /** The reader memorized something, which the lines under similar passages can be among. */
  memorized: boolean;
  /** The automatic scroll runs: the pages are vertical whatever the preference says. */
  scrolling: boolean;
  /** Choosing a direction ends the automatic scroll first. */
  endScroll: () => void;
  onClose: () => void;
}

/**
 * «العرض»: how the page looks and moves, one tap from the page instead of three (native `reader/DisplaySheet.kt`).
 * It writes the same preferences as Settings, and the page behind it follows at once. It stays short, so that the
 * page is in sight: «السمة» on one row that scrolls sideways, one background, that of the theme in effect, and what
 * does not change the look («إبقاء الشاشة مضاءة») or needs a word of explanation (the cream background) in Settings
 * alone.
 */
export function DisplaySheet({
  preferences,
  scale,
  memorized,
  scrolling,
  endScroll,
  onClose,
}: Props) {
  const t = useTranslations("Reader");
  return (
    <Sheet title={t("display")} beside="left" onClose={onClose}>
      <div className="settings grid grid-cols-1 gap-0.5 p-4">
        <DisplayRows
          preferences={preferences}
          scale={scale}
          memorized={memorized}
          scrolling={scrolling}
          endScroll={endScroll}
        />
      </div>
    </Sheet>
  );
}

function DisplayRows({
  preferences,
  scale,
  memorized,
  scrolling,
  endScroll,
}: Omit<Props, "onClose">) {
  const t = useTranslations("Reader");
  const h = useTranslations("Header");
  const s = useTranslations("ScrollNav");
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
      {scale !== "tafsirScale" && (
        <Switch
          label={t("similarMarks")}
          summary={s("similarMarksSummary")}
          checked={prefs.similarMarks}
          onChange={() => toggle("similarMarks")}
        >
          {prefs.similarMarks && memorized && <SimilarScope preferences={preferences} />}
        </Switch>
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
  summary,
  checked,
  onChange,
  children,
}: {
  label: string;
  /** For a name that does not say what the switch does. */
  summary?: string;
  checked: boolean;
  onChange: () => void;
  /** What there is to choose while it is on. */
  children?: ReactNode;
}) {
  return (
    <div className="display-row bg-card px-4">
      <label className="flex min-h-16 cursor-pointer items-center justify-between gap-4">
        <span className="py-2">
          {label}
          {summary && <small className="block text-muted-foreground">{summary}</small>}
        </span>
        <ReaderSwitch checked={checked} onChange={onChange} />
      </label>
      {children && <div className="settles pt-1 pb-3">{children}</div>}
    </div>
  );
}
