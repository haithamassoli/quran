import type { CSSProperties } from "react";
import type { QcfPage } from "./qcf";
import { BASELINE_CQW, FONT_CQW, placeRun, type RunInk, type TajweedRun } from "./tajweed/layout";

/**
 * One line's runs of a QCF 4 page font, each stretched over its ayah's words like the native `TajweedRun`: the
 * ordinary page in its plain face (mushaf.tsx) and the tajweed mushaf in its coloured one (tajweed/page.tsx). Only
 * the letters: the word boxes, markers and highlights stay the reader's own, so the text is hidden from assistive
 * technology, which reads the words' buttons.
 */
export function QcfRuns({
  font,
  runs,
  inks,
  className,
}: {
  font: QcfPage;
  runs: TajweedRun[];
  /** The ink of the runs, as the font has it. */
  inks: RunInk[] | undefined;
  className?: string;
}) {
  return runs.map((run, i) => {
    const { left, stretch } = placeRun(run, inks?.[i] ?? { left: 0, width: 0 });
    return (
      <span
        key={run.key}
        aria-hidden="true"
        className={className ? `qcf-run ${className}` : "qcf-run"}
        style={
          {
            fontFamily: `"${font.family}"`,
            insetInlineEnd: `${left * 100}%`,
            lineHeight: font.height,
            "--font": `${FONT_CQW}cqw`,
            "--baseline": `${BASELINE_CQW - font.ascent * FONT_CQW}cqw`,
            "--stretch": stretch,
          } as CSSProperties
        }
      >
        {run.glyphs}
      </span>
    );
  });
}
