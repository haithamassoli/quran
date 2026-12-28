import { X } from "lucide-react";
import { formatNumber } from "@/lib/format";
import { NumberField } from "../practice/fields";
import { Segmented } from "../segmented";
import type { HifzRecord, Scope } from "./model";
import { Section } from "./parts";
import { allUnits, juzs, pagesOfJuz, type UnitInfo } from "./store";
import type { Words } from "./words";

/** The parts of the mushaf a reader names; none of them is everything memorized. */
export type Parts = Pick<Scope, "juzs" | "surahs" | "pages">;
export const everything: Parts = { juzs: [], surahs: [], pages: [] };

/** What the reader chose, whichever of the three ways it was, each with a button that takes it out again. */
function Chosen({
  scope,
  words: { t, parts },
  onChange,
}: {
  scope: Parts;
  words: Words;
  onChange: (scope: Parts) => void;
}) {
  const names = parts(scope);
  const chips = (["juzs", "surahs", "pages"] as const).flatMap((of) =>
    names[of].map((name, at) => ({ of, name, at })),
  );
  if (!chips.length) return null;
  return (
    <ul className="flex flex-wrap gap-2" aria-label={t("chosen")}>
      {chips.map(({ of, name, at }) => (
        <li key={name}>
          <button
            type="button"
            className="hifz-chosen"
            aria-label={t("removePart", { name })}
            onClick={({ currentTarget }) => {
              // The button goes with its part, and must not take the focus with it.
              const { parentElement: item } = currentTarget;
              const next = item?.nextElementSibling ?? item?.previousElementSibling;
              next?.querySelector("button")?.focus();
              onChange({ ...scope, [of]: scope[of].filter((_, i) => i !== at) });
            }}
          >
            {name}
            <X aria-hidden />
          </button>
        </li>
      ))}
    </ul>
  );
}

/** The parts of the mushaf the reader knows something of. */
const knownUnits = ({ units }: HifzRecord) => units.flatMap(({ id }) => allUnits()[id] ?? []);

/** How the parts are being picked, and the range of pages that is on the screen and not added yet. */
export interface Picking {
  by: "all" | "juz" | "surah" | "page";
  first: number;
  last: number;
  /** The reader wrote the range and did not add it: without that it is only where the fields begin. */
  written: boolean;
}

export function pickingOf(scope: Parts, record: HifzRecord): Picking {
  const pages = knownUnits(record).map(({ page }) => page);
  const first = Math.min(...pages);
  return {
    by: scope.juzs.length
      ? "juz"
      : scope.surahs.length
        ? "surah"
        : scope.pages.length
          ? "page"
          : "all",
    first,
    last: Math.min(first + 4, Math.max(...pages)),
    written: false,
  };
}

const adding = (scope: Parts, first: number, last: number): Parts => ({
  ...scope,
  pages: scope.pages
    .filter((pages) => pages.first !== first || pages.last !== last)
    .concat({ first, last }),
});

/**
 * What a test begun now is about: a range the reader wrote is chosen to them, added or not. `undefined` while they took
 * nothing of what they opened, which does not ask for everything.
 */
export function chosenParts(scope: Parts, picking: Picking, record: HifzRecord): Parts | undefined {
  const { by, first, last, written } = picking;
  const known = () => knownUnits(record).some(({ page }) => page >= first && page <= last);
  if (by === "page" && written && known()) return adding(scope, first, last);
  const none = !scope.juzs.length && !scope.surahs.length && !scope.pages.length;
  return none && by !== "all" ? undefined : scope;
}

/** A range of pages to add to what is chosen, between the first and the last page the reader knows something of. */
function PageRange({
  known,
  range: { first, last },
  words: { t },
  write,
  add,
}: {
  known: UnitInfo[];
  range: Picking;
  words: Words;
  write: (first: number, last: number) => void;
  add: () => void;
}) {
  const min = Math.min(...known.map(({ page }) => page));
  const max = Math.max(...known.map(({ page }) => page));
  const some = known.some(({ page }) => page >= first && page <= last);
  return (
    <div className="hifz-field">
      <NumberField
        label={t("firstPage")}
        min={min}
        max={max}
        value={first}
        onChange={(page) => write(page, Math.max(page, last))}
      />
      <NumberField
        label={t("lastPage")}
        min={first}
        max={max}
        value={last}
        onChange={(page) => write(first, page)}
      />
      {!some && <p className="text-sm text-muted-foreground">{t("noneThere")}</p>}
      <button type="button" className="pill tonal" disabled={!some} onClick={add}>
        {t("addPages")}
      </button>
    </div>
  );
}

/** «من أين؟»: ajza', surahs and pages together, and only those the reader knows something of. */
export function From({
  record,
  scope,
  picking,
  words,
  onPicking,
  onChange,
}: {
  record: HifzRecord;
  scope: Parts;
  picking: Picking;
  words: Words;
  onPicking: (picking: Picking) => void;
  onChange: (scope: Parts) => void;
}) {
  const { t } = words;
  const { by } = picking;
  const known = knownUnits(record);
  const cells = {
    juz: () =>
      juzs.filter((juz) => {
        const [first, last] = pagesOfJuz(juz);
        return known.some(({ page }) => page >= first && page <= last);
      }),
    surah: () => [...new Set(known.map(({ surah }) => surah))],
  };
  const toggle = (list: number[], one: number) =>
    list.includes(one)
      ? list.filter((other) => other !== one)
      : [...list, one].sort((a, b) => a - b);
  return (
    <Section title={t("from")}>
      <div className="flex flex-col gap-2">
        <Segmented
          label={t("from")}
          className="plan-tabs"
          value={by}
          choices={[
            { value: "all", label: t("everything") },
            ...(["juz", "surah", "page"] as const).map((value) => ({
              value,
              label: t(`by.${value}`),
            })),
          ]}
          onChange={(by) => {
            // Pages written there are chosen, also by who goes on to pick a surah too.
            onChange(by === "all" ? everything : (chosenParts(scope, picking, record) ?? scope));
            onPicking({ ...picking, by, written: false });
          }}
        />
        {by !== "page" && (
          <p className="px-1 text-sm text-muted-foreground">
            {t(by === "all" ? "allHint" : "knownHint")}
          </p>
        )}
        {(by === "juz" || by === "surah") && (
          <div className="hifz-cells hifz-parts" data-by={by}>
            {cells[by]().map((number) => {
              const of = by === "juz" ? "juzs" : "surahs";
              return (
                <button
                  key={number}
                  type="button"
                  aria-label={by === "juz" ? t("juz", { number: formatNumber(number) }) : undefined}
                  aria-pressed={scope[of].includes(number)}
                  onClick={() => onChange({ ...scope, [of]: toggle(scope[of], number) })}
                >
                  {by === "juz" ? formatNumber(number) : words.surah(number)}
                </button>
              );
            })}
          </div>
        )}
        {by === "page" && (
          <PageRange
            known={known}
            range={picking}
            words={words}
            write={(first, last) => onPicking({ ...picking, first, last, written: true })}
            add={() => {
              onChange(adding(scope, picking.first, picking.last));
              onPicking({ ...picking, written: false });
            }}
          />
        )}
        <Chosen scope={scope} words={words} onChange={onChange} />
      </div>
    </Section>
  );
}
