import { useState } from "react";
import { Segmented } from "../segmented";
import { GoalEdit, KhatmaEdit, SurahEdit } from "./edit";
import type { Kind, PlanCommand } from "./model";
import { Tabs } from "./parts";
import type { Wird } from "./store";
import type { WirdWords } from "./words";

const kinds: Kind[] = ["khatma", "surah", "reading", "tafsir"];

const kindOf = (start: PlanCommand | undefined): Kind =>
  start?.type === "goal" ? start.kind : start?.type === "surah" ? "surah" : "khatma";

/** «ورد مخصص»: any wird on one page, the same forms a wird is changed with. [start] is what an offer has. */
export function Custom({
  wird,
  words,
  start,
  done,
  bar,
}: {
  wird: Wird;
  words: WirdWords;
  start?: PlanCommand;
  done: () => void;
  /** Where the kinds go instead of over the form, in a low window. */
  bar: HTMLElement | null;
}) {
  const { t } = words;
  const [kind, setKind] = useState<Kind>(() => kindOf(start));
  // Those looked at stay in the page, so that going back to one finds its answers.
  const [seen, setSeen] = useState([kind]);
  const form = { wird, words, start, done, fresh: true };
  return (
    <>
      <Tabs bar={bar}>
        <div className="mx-auto w-full max-w-[38rem]">
          <Segmented
            label={t("custom")}
            className="plan-tabs"
            value={kind}
            choices={kinds.map((value) => ({ value, label: t(`kind.${value}`) }))}
            onChange={(next) => {
              setKind(next);
              setSeen((before) => (before.includes(next) ? before : [...before, next]));
            }}
          />
        </div>
      </Tabs>
      {seen.map((one) => (
        <div key={one} className={one === kind ? "contents" : "hidden"}>
          {one === "khatma" ? (
            <KhatmaEdit {...form} />
          ) : one === "surah" ? (
            <SurahEdit {...form} />
          ) : (
            <GoalEdit kind={one} {...form} />
          )}
        </div>
      ))}
    </>
  );
}
