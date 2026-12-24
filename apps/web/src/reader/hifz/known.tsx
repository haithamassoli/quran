import { useMemo, useState } from "react";
import { formatNumber } from "@/lib/format";
import { Segmented } from "../segmented";
import type { Catalog } from "../types";
import type { HifzRecord, Known, Strength, View } from "./model";
import { pageLook } from "./model";
import { Choices, StrengthIcon } from "./parts";
import { allUnits, juzs, pagesOfJuz, type UnitInfo, unitsOfPages } from "./store";
import { useWords } from "./words";

/** What is memorized while it is being said, by unit; a part of one keeps its ayahs until the whole is chosen. */
export type Draft = ReadonlyMap<number, Known>;

/** What the record has already, as the reader finds it here. */
export function draftOf(record: HifzRecord, view: Pick<View, "pages">): Draft {
  const units = allUnits();
  return new Map(
    record.units.map(({ id, from, to, base, results }) => {
      const strength = results.length
        ? (pageLook(view.pages[(units[id]?.page ?? 1) - 1] ?? 0)?.strength ?? "untested")
        : (base.claim ?? base.strength);
      return [id, { unit: id, strength, from, to }];
    }),
  );
}

export const everything = (): Draft =>
  new Map(allUnits().map(({ id }) => [id, { unit: id, strength: "untested" }]));

/**
 * What to tell the record so that it holds [draft] in place of [before]. Only what differs: a unit said again is taken
 * at the reader's word, and loses what a placement test found of it.
 */
export function changes(before: Draft, draft: Draft) {
  const same = (known: Known) => {
    const had = before.get(known.unit);
    return had?.strength === known.strength && had.from === known.from && had.to === known.to;
  };
  return {
    gone: [...before.keys()].filter((unit) => !draft.has(unit)),
    known: [...draft.values()].filter((known) => !same(known)),
  };
}

const tabs = ["juz", "surah", "page"] as const;
type Tab = (typeof tabs)[number];
interface Cell {
  id: string;
  /** What the cell shows, and its whole name for a screen reader and the question under it. */
  text: string;
  name: string;
  units: readonly UnitInfo[];
}

export function KnownPicker({
  catalog,
  draft,
  onChange,
  previous,
}: {
  catalog: Catalog;
  draft: Draft;
  onChange: (draft: Draft) => void;
  /** The pages of the plan the reader had before there was a record: offered, since they may not know them. */
  previous?: [first: number, last: number];
}) {
  const words = useWords(catalog);
  const { t } = words;
  const [tab, setTab] = useState<Tab>("juz");
  const [last, setLast] = useState<Cell>();
  const cells = useMemo((): Cell[] => {
    if (tab === "surah")
      return catalog.surahs.map(({ surah, name }) => ({
        id: `surah-${surah}`,
        text: name,
        name: t("surahName", { name }),
        units: allUnits().filter((unit) => unit.surah === surah),
      }));
    const cell = (number: number, name: string, units: readonly UnitInfo[]) => ({
      id: `${tab}-${number}`,
      text: formatNumber(number),
      name,
      units,
    });
    return tab === "juz"
      ? juzs.map((juz) =>
          cell(juz, t("juz", { number: formatNumber(juz) }), unitsOfPages(...pagesOfJuz(juz))),
        )
      : Array.from({ length: 604 }, (_, i) =>
          cell(i + 1, t("page", { number: formatNumber(i + 1) }), unitsOfPages(i + 1)),
        );
  }, [tab, catalog, t]);

  function put(units: readonly { id: number }[], strength: Strength) {
    const next = new Map(draft);
    for (const { id } of units) next.set(id, { unit: id, strength });
    onChange(next);
  }
  function toggle(cell: Cell) {
    if (cell.units.every(({ id }) => draft.has(id))) {
      const next = new Map(draft);
      for (const { id } of cell.units) next.delete(id);
      onChange(next);
      setLast(undefined);
      return;
    }
    // What is chosen in it already keeps what was said of it.
    put(
      cell.units.filter(({ id }) => !draft.has(id)),
      "untested",
    );
    setLast(cell);
  }
  const rated = last
    ? last.units.map(({ id }) => ({ id }))
    : [...draft.keys()].map((id) => ({ id }));
  const said = new Set(rated.map(({ id }) => draft.get(id)?.strength));
  const [only] = said;
  return (
    <>
      <p className="px-1 text-muted-foreground">{t("knownHint")}</p>
      <Segmented
        label={t("knownBy")}
        className="hifz-tabs"
        value={tab}
        choices={tabs.map((value) => ({ value, label: t(`by.${value}`) }))}
        onChange={(value) => {
          setTab(value);
          setLast(undefined);
        }}
      />
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          className="hifz-chip"
          onClick={() => {
            put(
              allUnits().filter(({ id }) => !draft.has(id)),
              "untested",
            );
            setLast(undefined);
          }}
        >
          {t("quran")}
        </button>
        {previous && (
          <button
            type="button"
            className="hifz-chip"
            onClick={() => {
              put(
                unitsOfPages(...previous).filter(({ id }) => !draft.has(id)),
                "untested",
              );
              setLast(undefined);
            }}
          >
            {t("previousPlan", { pages: words.pages(...previous) })}
          </button>
        )}
        <button
          type="button"
          className="hifz-chip"
          disabled={!draft.size}
          onClick={() => {
            onChange(new Map());
            setLast(undefined);
          }}
        >
          {t("clear")}
        </button>
      </div>
      <div className="hifz-cells" data-by={tab}>
        {cells.map((cell) => {
          const chosen = cell.units.flatMap(({ id }) => draft.get(id) ?? []);
          const whole = chosen.length === cell.units.length;
          const [first] = chosen;
          const strength =
            first && chosen.every((known) => known.strength === first.strength)
              ? first.strength
              : undefined;
          return (
            <button
              key={cell.id}
              type="button"
              aria-pressed={whole ? true : chosen.length ? "mixed" : false}
              aria-label={strength ? `${cell.name}، ${words.strength(strength)}` : cell.name}
              data-strength={whole ? (strength ?? "mixed") : undefined}
              data-last={cell.id === last?.id ? "" : undefined}
              onClick={() => toggle(cell)}
            >
              <span className="truncate">{cell.text}</span>
              {whole && strength && strength !== "untested" && <StrengthIcon strength={strength} />}
            </button>
          );
        })}
      </div>
      {draft.size > 0 && (
        <div className="hifz-ask" aria-live="polite">
          <Choices
            className="five"
            label={last ? t("howFirm", { what: last.name }) : t("howFirmAll")}
            choices={(["strong", "fair", "weak", "lost", "untested"] as const).map((value) => ({
              value,
              label: t(`say.${value}`),
            }))}
            value={said.size === 1 ? only : undefined}
            onChange={(strength) => put(rated, strength)}
          />
        </div>
      )}
    </>
  );
}

/** How much [draft] is, in pages. Two halves of two pages are one, as in the totals of the record (HifzSummary). */
export function pagesIn(draft: Draft) {
  const whole = new Map<number, number>();
  for (const { page, lines } of allUnits()) whole.set(page, (whole.get(page) ?? 0) + lines);
  let pages = 0;
  for (const { id, page, lines } of allUnits())
    if (draft.has(id)) pages += lines / (whole.get(page) ?? lines);
  // The parts of a whole page do not add up to exactly one.
  return Math.ceil(pages - 1e-6);
}
