import { Check } from "lucide-react";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { Segmented } from "../segmented";
import type { Command } from "./model";
import { Halves, Stepper } from "./parts";
import type { Wird } from "./store";
import type { WirdWords } from "./words";

/** A juz is twenty pages, as the khatma counts it. */
const quick = { pages: [1, 5, 10, 20], minutes: [5, 10, 15, 30] } as const;
/** Where the amount starts: a sitting's worth, as the design has it. */
const first = { pages: 5, minutes: 10 } as const;

/**
 * «قرأت من مصحفي»: pages or minutes read away from the app, added to today, and «أتممت الورد» for all the mushaf's wirds
 * still lack (shared/core `toComplete`). [tafsir]: minutes of tafsir instead. What was added by hand today can be taken
 * back as a whole.
 */
export function ByHand({
  wird: { book, on, today, send },
  tafsir,
  pages: startWithPages,
  words,
  done,
}: {
  wird: Wird;
  tafsir: boolean;
  /** Pages rather than minutes at first: the main wird counts them. */
  pages: boolean;
  words: WirdWords;
  done: () => void;
}) {
  const { t, amountAfter } = words;
  const start = startWithPages && !tafsir ? "pages" : "minutes";
  const [unit, setUnit] = useState<keyof typeof first>(start);
  const [value, setValue] = useState<number>(first[start]);
  const pages = unit === "pages";
  // A pause asks for nothing, though what is read in it still counts.
  const complete = tafsir || on.paused ? null : book.toComplete(today);
  const { handPages, handMinutes, handTafsir } = on.read;
  const added = tafsir
    ? handTafsir
      ? amountAfter(handTafsir, false)
      : ""
    : [handPages && amountAfter(handPages, true), handMinutes && amountAfter(handMinutes, false)]
        .filter(Boolean)
        .join(" و");
  const sendAndClose = (...commands: Command[]) => {
    if (send(...commands)) done();
  };
  return (
    <Halves
      form
      first={
        <>
          <p className="px-1 text-muted-foreground">{t("handHint")}</p>
          {!tafsir && (
            <Segmented
              label={t("handTitle")}
              className="plan-tabs"
              value={unit}
              choices={[
                { value: "pages", label: t("pages") },
                { value: "minutes", label: t("minutes") },
              ]}
              onChange={(next) => {
                setUnit(next);
                setValue(first[next]);
              }}
            />
          )}
        </>
      }
      second={
        <>
          <div className="wird-card">
            <Stepper
              value={value}
              unit={words.unit(value, pages)}
              label={t(unit)}
              step={pages ? 1 : 5}
              onChange={setValue}
            />
          </div>
          <div className="grid grid-cols-4 gap-2">
            {quick[unit].map((more) => (
              <button
                key={more}
                type="button"
                className="wird-quick"
                onClick={() => setValue((now) => Math.min(600, now + more))}
              >
                {pages && more === 20 ? t("handJuz") : `+${formatNumber(more)}`}
              </button>
            ))}
          </div>
          {added && (
            <div className="wird-card flex items-center gap-3">
              <p className="min-w-0 flex-1 text-sm">{t("handAlready", { amount: added })}</p>
              <button
                type="button"
                className="pill text-destructive"
                onClick={() =>
                  sendAndClose({
                    type: "add",
                    day: today,
                    pages: tafsir ? 0 : -handPages,
                    minutes: tafsir ? 0 : -handMinutes,
                    tafsir: tafsir ? -handTafsir : 0,
                  })
                }
              >
                {t("handRemove")}
              </button>
            </div>
          )}
        </>
      }
      foot={
        <div className="plan-foot">
          <button
            type="button"
            className="primary-btn wird-main flex-1"
            disabled={value <= 0}
            onClick={() =>
              sendAndClose({
                type: "add",
                day: today,
                ...(tafsir ? { tafsir: value } : pages ? { pages: value } : { minutes: value }),
              })
            }
          >
            {t("handAdd")}
          </button>
          {complete && (
            <button
              type="button"
              className="pill tonal wird-main flex-1"
              onClick={() => sendAndClose(JSON.parse(complete) as Command)}
            >
              <Check aria-hidden className="size-5" />
              {t("handComplete")}
            </button>
          )}
        </div>
      }
    />
  );
}
