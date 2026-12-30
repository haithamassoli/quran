import { Check } from "lucide-react";
import { useTranslations } from "next-intl";
import { Lines } from "../hifz/parts";
import { remindersKey } from "../reminders/present";
import { prayers } from "../reminders/words";
import { recall } from "../settings";
import { Act, type HifzToday } from "./day";
import type { Stop, Which } from "./model";
import { keyOf } from "./parts";
import type { Wird } from "./store";
import type { WirdWords } from "./words";

/** The prayer the reader chose to be reminded of a surah after, by its number: 0 for Fajr. */
function chosenPrayers() {
  try {
    // The settings as they are stored, without the planner of the reminders, which would bring all the cities.
    const { wirdSurahs } = JSON.parse(recall(remindersKey) ?? "{}");
    return Object.fromEntries(
      Object.entries<{ prayer?: unknown } | null>(wirdSurahs ?? {}).flatMap(([surah, at]) =>
        prayers.some((prayer) => Number(prayer) === at?.prayer) ? [[surah, at?.prayer]] : [],
      ),
    );
  } catch {
    return {};
  }
}

/** Today over the prayers; empty when it asks for nothing. */
export const stopsOf = ({ book, today }: Wird): Stop[] =>
  JSON.parse(book.prayers(today, JSON.stringify(chosenPrayers())));

/** «الصلوات»: the same portions of today, shared out over the five prayers as a suggestion, and what was read of them. */
export function Prayers({
  stops,
  hifz,
  words,
  goOn,
  openHifz,
}: {
  stops: Stop[];
  hifz: HifzToday;
  words: WirdWords;
  goOn: (which: Which) => void;
  openHifz: () => void;
}) {
  const { t, amount, pagesAt } = words;
  const prayerNames = useTranslations("Reminders.text.prayers");
  const recited = hifz && (hifz.due || hifz.done) ? hifz : null;
  const shown = stops.map(({ prayer, parts }) => ({
    prayer,
    parts: [
      ...parts.map((part) => ({
        key: keyOf(part),
        name: words.name(part),
        what:
          part.first !== null && part.last !== null && part.last - part.first < part.amount
            ? `${amount(part.amount, part.pages)} · ${pagesAt(part.first, part.last)}`
            : amount(part.amount, part.pages),
        done: part.done,
        start: false,
        act: () => goOn(part),
      })),
      // The quiet after Fajr is for memorizing.
      ...(recited && prayer === 0
        ? [{ ...recited, key: "hifz", start: !recited.begun, act: openHifz }]
        : []),
    ],
  }));
  const next = shown.find(({ parts }) => parts.some(({ done }) => !done))?.prayer;
  return (
    <>
      <p className="px-1 text-sm text-muted-foreground">{t("prayersHint")}</p>
      <ol className="wird-stops">
        {shown.map(({ prayer, parts }) => {
          const over = parts.length > 0 && parts.every(({ done }) => done);
          const name = t("after", {
            prayer: prayerNames(prayers[prayer] ?? "0"),
          });
          return (
            <li
              key={prayer}
              data-state={over ? "done" : prayer === next ? "next" : parts.length ? "due" : "none"}
              aria-current={prayer === next ? "step" : undefined}
            >
              <span className="wird-stop-mark" aria-hidden>
                {over && <Check strokeWidth={3} className="size-4" />}
              </span>
              <div className="wird-stop">
                <h4>
                  {name}
                  {over && (
                    <span className="wird-stop-over">
                      <span className="sr-only">{`، ${t("legend.done")}: `}</span>
                      {parts.map((part) => part.name).join("، ")}
                    </span>
                  )}
                </h4>
                {!over && parts.length > 0 && (
                  <ul className="plan-rows">
                    {parts.map((part) => (
                      <li key={part.key} className="wird-row wird-item">
                        <Lines title={part.name} detail={part.what} />
                        <Act
                          name={`${part.name} ${name}`}
                          done={part.done}
                          start={part.start}
                          main={prayer === next}
                          words={words}
                          act={part.act}
                        />
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </li>
          );
        })}
      </ol>
    </>
  );
}
