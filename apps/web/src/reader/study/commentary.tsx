import { formatNumber } from "@/lib/format";
import { parseStudyText } from "./text";

export function Commentary({ text }: { text: string }) {
  const { runs, notes } = parseStudyText(text);
  return (
    <div className="font-naskh text-[1.35em] leading-[2] wrap-anywhere whitespace-pre-line">
      {runs.map((run) => {
        switch (run.kind) {
          case "quote":
            return (
              <span
                key={run.offset}
                className="text-[#007440] dark:text-primary sepia:text-primary"
              >
                {run.text}
              </span>
            );
          case "heading":
            return (
              <strong key={run.offset} className="text-primary">
                {run.text}
              </strong>
            );
          case "emphasis":
            return <strong key={run.offset}>{run.text}</strong>;
          case "footnote":
            return (
              <sup key={run.offset} className="text-primary">
                [{run.text}]
              </sup>
            );
          default:
            return run.text;
        }
      })}
      {notes.length > 0 && (
        <ol className="mt-4 border-t pt-3 text-[1.125em] text-muted-foreground">
          {notes.map((note, index) => {
            const number = formatNumber(index + 1);
            return (
              <li key={number}>
                [{number}] {note}
              </li>
            );
          })}
        </ol>
      )}
    </div>
  );
}
