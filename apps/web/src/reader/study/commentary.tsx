import { formatNumber } from "@/lib/format";
import { parseStudyText } from "./text";

type Run = ReturnType<typeof parseStudyText>["runs"][number];

function Styled({ run }: { run: Run }) {
  switch (run.kind) {
    case "quote":
      return (
        <span className="text-[#007440] dark:text-primary sepia:text-primary">{run.text}</span>
      );
    case "heading":
      return <strong className="text-primary">{run.text}</strong>;
    case "emphasis":
      return <strong>{run.text}</strong>;
    case "footnote":
      return <sup className="text-primary">[{run.text}]</sup>;
    default:
      return run.text;
  }
}

/**
 * A study text with its markup styled, and its footnotes listed under it. A footnote's own markup (a quotation in
 * braces) is styled as the text's is, as «نسخ النص» flattens it (copy.ts).
 */
export function Commentary({ text }: { text: string }) {
  const { runs, notes } = parseStudyText(text);
  return (
    <div className="font-naskh text-[1.35em] leading-[2] wrap-anywhere whitespace-pre-line">
      {runs.map((run) => (
        <Styled key={run.offset} run={run} />
      ))}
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
