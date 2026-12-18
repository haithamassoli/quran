import type { CSSProperties } from "react";
import type { QcfPage } from "./qcf";
import { BASELINE_CQW, FONT_CQW, stretch, type TajweedRun } from "./tajweed/layout";

/**
 * One line's runs of a QCF 4 page font, each stretched over its ayah's words like the native `TajweedRun`: the
 * ordinary page in its plain face (mushaf.tsx) and the tajweed mushaf in its coloured one (tajweed/page.tsx). Only
 * the letters: the word boxes, markers and highlights stay the reader's own, so the text is hidden from assistive
 * technology, which reads the words' buttons.
 */
export function QcfRuns({
  font,
  runs,
  widths,
  className,
}: {
  font: QcfPage;
  runs: TajweedRun[];
  /** The runs' natural widths in em, as measured with the face. */
  widths: number[] | undefined;
  className?: string;
}) {
  return runs.map((run, i) => (
    <span
      key={run.key}
      aria-hidden="true"
      className={className ? `qcf-run ${className}` : "qcf-run"}
      style={
        {
          fontFamily: `"${font.family}"`,
          insetInlineEnd: `${run.left * 100}%`,
          lineHeight: font.height,
          "--font": `${FONT_CQW}cqw`,
          "--baseline": `${BASELINE_CQW - font.ascent * FONT_CQW}cqw`,
          "--stretch": stretch(run, widths?.[i] ?? 0),
        } as CSSProperties
      }
    >
      {run.glyphs}
    </span>
  ));
}
