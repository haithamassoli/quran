import { coversPage, hifzGrade } from "@/lib/quran";
import type { Word } from "../types";
import type { Grade, HifzRecord, Recitation } from "./model";
import type { UnitInfo } from "./store";

/** What a take recited whole of one unit, before the mistakes in it are counted. */
export interface Taken {
  unit: number;
  from: number;
  to: number;
  /** Neither memorized nor in today's lesson: it joins the record only when the reader says so. */
  unknown: boolean;
  lines: number;
  words: Pick<Word, "key" | "ayah" | "line">[];
}

/**
 * The units a take over [words] recited whole, by the words it [reached]: heard, or noted as missed. Of a unit known
 * in part, or being learned, that part is what has to be whole. Less than that says nothing of it and is left out.
 */
export function takenUnits(
  words: Word[],
  units: UnitInfo[],
  reached: ReadonlySet<number>,
  { units: known, day }: Pick<HifzRecord, "units" | "day">,
): Taken[] {
  return units.flatMap((unit) => {
    const own = words.filter(
      (w) => w.surah === unit.surah && w.ayah >= unit.firstAyah && w.ayah <= unit.lastAyah,
    );
    const within = (from: number, to: number) => own.filter((w) => w.ayah >= from && w.ayah <= to);
    const parts = [
      known.find(({ id }) => id === unit.id),
      day?.items.find((item) => item.part === "new" && item.unit === unit.id),
    ].flatMap((part) => (part ? [part] : []));
    const candidates = parts.length ? parts : [{ from: unit.firstAyah, to: unit.lastAyah }];
    const whole = candidates.filter(({ from, to }) => {
      const part = within(from, to);
      return part.length > 0 && coversPage(part.map(({ key }) => reached.has(key)));
    });
    if (!whole.length) return [];
    const from = Math.min(...whole.map((part) => part.from));
    const to = Math.max(...whole.map((part) => part.to));
    const taken = within(from, to);
    const all = from === unit.firstAyah && to === unit.lastAyah;
    const lines = all ? unit.lines : new Set(taken.map(({ line }) => line)).size;
    return [{ unit: unit.id, from, to, unknown: !parts.length, lines, words: taken }];
  });
}

/** How much of [taken] went wrong, by the words that did. The rule counts lines; the ayahs are kept to come back to. */
export function faultsIn({ words }: Pick<Taken, "words">, wrong: ReadonlySet<number>) {
  const missed = words.filter(({ key }) => wrong.has(key));
  return {
    faults: new Set(missed.map(({ line }) => line)).size,
    ayahs: [...new Set(missed.map(({ ayah }) => ayah))],
  };
}

/** The recitation of [taken], with the grade its mistakes come to unless the reader [chose] one. */
export function recitationOf(
  taken: Taken,
  wrong: ReadonlySet<number>,
  at: number,
  chose?: Grade,
): Recitation {
  const { faults, ayahs } = faultsIn(taken, wrong);
  const grade = chose ?? (hifzGrade(faults, taken.lines) as Grade);
  return { unit: taken.unit, from: taken.from, to: taken.to, at, grade, faults, ayahs };
}
