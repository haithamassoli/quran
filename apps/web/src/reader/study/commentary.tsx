import { useMemo } from "react";
import { formatNumber } from "@/lib/format";
import type { EntryTarget } from "../annotations/selection";
import { AnnotatedText, Styled } from "../annotations/text";
import { parseStudyText } from "./text";

/**
 * A study text with its markup styled, and its footnotes listed under it. A footnote's own markup (a quotation in
 * braces) is styled as the text's is, as «نسخ النص» flattens it (copy.ts).
 *
 * With the [entry] it is (a tafsir of an ayah, in the tafsir mode or the study sheet), the reader can highlight its
 * segments and write notes on them (annotations/text.tsx); the word panel's texts take none.
 */
export function Commentary({ text, entry }: { text: string; entry?: Omit<EntryTarget, "text"> }) {
  const { runs, notes } = useMemo(() => parseStudyText(text), [text]);
  return (
    <div className="font-naskh text-[1.35em] leading-[2] wrap-anywhere whitespace-pre-line">
      {entry ? (
        <AnnotatedText raw={text} runs={runs} entry={entry} />
      ) : (
        runs.map((run) => <Styled key={run.offset} run={run} />)
      )}
      {notes.length > 0 && (
        <ol className="mt-4 border-t pt-3 text-[1.125em] text-muted-foreground">
          {notes.map((note, index) => {
            const number = formatNumber(index + 1);
            return (
              <li key={number}>
                [{number}]{" "}
                {parseStudyText(note).runs.map((run) => (
                  <Styled key={run.offset} run={run} />
                ))}
              </li>
            );
          })}
        </ol>
      )}
    </div>
  );
}
