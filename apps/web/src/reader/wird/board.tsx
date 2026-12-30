import { Check, Minus } from "lucide-react";
import { formatNumber } from "@/lib/format";
import { lookOf, squareLabel } from "./day";
import type { Board } from "./model";
import { keyOf, shareOf } from "./parts";
import type { WirdWords } from "./words";
import { weekdayOf } from "./words";

/** A week of every wird, a day beside the other: what was kept and what is left is seen at once. */
export function WeekTable({
  board: { lines, days },
  today,
  title,
  words,
}: {
  board: Board;
  today: number;
  title: string;
  words: WirdWords;
}) {
  const { t } = words;
  return (
    <table className="wird-table" style={{ "--rows": lines.length } as React.CSSProperties}>
      <caption className="sr-only">{title}</caption>
      <thead>
        <tr>
          <td />
          {days.map(({ day }) => (
            <th
              key={day}
              scope="col"
              data-today={day === today ? "" : undefined}
              aria-current={day === today ? "date" : undefined}
            >
              <span aria-hidden>
                {words.initial(weekdayOf(day))}
                <b>{words.dayNumber(day)}</b>
              </span>
              <span className="sr-only">{words.day(day, today)}</span>
            </th>
          ))}
        </tr>
      </thead>
      <tbody>
        {lines.map((line) => (
          <tr key={keyOf(line)}>
            <th scope="row">{words.name(line)}</th>
            {line.cells.map((stand, i) => {
              const day = days[i]?.day ?? 0;
              const look = lookOf(stand, day, today);
              const asked = !["none", "rest", "paused", "open"].includes(look);
              return (
                <td key={day} data-today={day === today ? "" : undefined}>
                  {asked || stand.value > 0 ? (
                    <span
                      className="wird-cell"
                      data-look={look}
                      style={
                        look === "part"
                          ? ({ "--share": `${shareOf(stand) * 100}%` } as React.CSSProperties)
                          : undefined
                      }
                      aria-hidden
                    >
                      {look === "done" && <Check strokeWidth={3} className="size-[65%]" />}
                    </span>
                  ) : (
                    <Minus className="wird-cell-rest" aria-hidden />
                  )}
                  <span className="sr-only">
                    {look === "open" && stand.value > 0
                      ? words.amount(stand.value, stand.pages)
                      : t(`state.${look}`)}
                  </span>
                </td>
              );
            })}
          </tr>
        ))}
      </tbody>
    </table>
  );
}

/** A month of every wird: under each day a dot for each wird it asked for, filled once it was done. */
export function MonthDots({
  board: { lines, days },
  blanks,
  today,
  words,
  picked,
  pick,
}: {
  board: Board;
  /** The days of the first week that are not of the month. */
  blanks: number;
  today: number;
  words: WirdWords;
  picked: number | undefined;
  pick: (day: number) => void;
}) {
  const { t } = words;
  return (
    <>
      <ol className="wird-calendar dots">
        {Array.from({ length: blanks }, (_, i) => (
          // biome-ignore lint/suspicious/noArrayIndexKey: empty cells before the first day, which never move.
          <li key={`blank-${i}`} aria-hidden />
        ))}
        {days.map((square, i) => (
          <li key={square.day}>
            <button
              type="button"
              aria-current={square.day === today ? "date" : undefined}
              aria-pressed={picked === square.day}
              aria-label={squareLabel(square, today, words)}
              onClick={() => pick(square.day)}
            >
              <span>{formatNumber(i + 1)}</span>
              <span className="wird-dots" aria-hidden>
                {lines.map((line) => {
                  const stand = line.cells[i];
                  return stand && stand.target > 0 && stand.state !== "paused" ? (
                    <i key={keyOf(line)} data-look={lookOf(stand, square.day, today)} />
                  ) : null;
                })}
              </span>
            </button>
          </li>
        ))}
      </ol>
      <ul className="wird-legend dots">
        <li>
          <i data-look="done" aria-hidden />
          {t("dot.done")}
        </li>
        <li>
          <i data-look="due" aria-hidden />
          {t("dot.left")}
        </li>
      </ul>
    </>
  );
}
