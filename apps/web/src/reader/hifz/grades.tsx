import { Check, Plus } from "lucide-react";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import type { Catalog } from "../types";
import { type Grade, grades, type Recitation } from "./model";
import { GradeChoice } from "./parts";
import { allUnits, sendHifz } from "./store";
import { recitationOf, type Taken } from "./take";
import { useWords } from "./words";
import "./hifz.css";

/** What a finished take changes in «حفظي»: the grade its mistakes come to, for the reader to agree with or change. */
export interface Graded {
  taken: Taken[];
  at: number;
  /** Units the reader graded over the app, and whether they took in what was not memorized. */
  chose: Record<number, Grade>;
  added: boolean;
}

/**
 * Records [graded] with the words that went [wrong], again after each change of either: the same time tells the
 * record that it is the same recitation. Returns what it holds now.
 */
export function recordTake(
  { taken, at, chose, added }: Graded,
  wrong: ReadonlySet<number>,
  seconds?: number,
) {
  const recitations = taken
    .filter(({ unknown }) => added || !unknown)
    .map((unit) => recitationOf(unit, wrong, at, chose[unit.unit]));
  const saved = !recitations.length || sendHifz({ type: "recite", recitations, seconds });
  return { recitations, saved };
}

export function TakeGrades({
  catalog,
  graded,
  recitations,
  onChange,
}: {
  catalog: Catalog;
  graded: Graded;
  recitations: Recitation[];
  onChange: (graded: Graded) => void;
}) {
  const words = useWords(catalog);
  const { t } = words;
  // Said for as long as the review is open: adding takes the button away.
  const [added, setAdded] = useState(false);
  const { taken, chose } = graded;
  const waiting = taken.some(({ unknown }) => unknown) && !graded.added;
  const units = allUnits();
  const name = ({ unit, from, to }: Pick<Recitation, "unit" | "from" | "to">) => {
    const info = units[unit];
    const whole = !info || (from === info.firstAyah && to === info.lastAyah);
    return words.run({
      part: whole ? "round" : "new",
      surah: info?.surah ?? 1,
      firstPage: info?.page ?? 1,
      lastPage: info?.page ?? 1,
      firstAyah: from ?? 1,
      lastAyah: to ?? 1,
    });
  };
  const choose = (unit: number, grade: Grade) =>
    onChange({ ...graded, chose: { ...chose, [unit]: grade } });
  const [only] = recitations;
  return (
    <section className="hifz-card" aria-label={t("take.title")}>
      {only && (
        <>
          <h3 className="font-semibold">
            {t("take.title")}
            {recitations.length === 1 && ` · ${name(only)}`}
          </h3>
          <p className="mb-3 text-sm text-muted-foreground">{t("take.hint")}</p>
          {recitations.length === 1 ? (
            <GradeChoice
              hideLabel
              label={t("session.how")}
              name={(grade) => t(`grade.${grade}`)}
              value={only.grade}
              onChange={(grade) => choose(only.unit, grade)}
            />
          ) : (
            // A long passage has a page of grades of its own: each is one choice in a row.
            <ul className="space-y-2">
              {recitations.map((recitation) => (
                <li key={recitation.unit}>
                  <label className="flex items-center justify-between gap-2">
                    {name(recitation)}
                    <select
                      className="pill bg-secondary"
                      value={recitation.grade}
                      onChange={(e) => choose(recitation.unit, e.target.value as Grade)}
                    >
                      {grades.map((grade) => (
                        <option key={grade} value={grade}>
                          {t(`grade.${grade}`)}
                        </option>
                      ))}
                    </select>
                  </label>
                </li>
              ))}
            </ul>
          )}
        </>
      )}
      {waiting && (
        <div className={only && "mt-4"}>
          <p className="mb-2 text-sm">
            {t("take.new")}{" "}
            <span className="text-muted-foreground">
              {t("pages", {
                count: taken.filter(({ unknown }) => unknown).length,
                formatted: formatNumber(taken.filter(({ unknown }) => unknown).length),
              })}
            </span>
          </p>
          <button
            type="button"
            className="pill tonal"
            onClick={() => {
              setAdded(true);
              onChange({ ...graded, added: true });
            }}
          >
            <Plus aria-hidden />
            {t("take.add")}
          </button>
        </div>
      )}
      {added && (
        <p role="status" className="mt-3 flex items-center gap-1.5 text-sm text-primary">
          <Check className="size-4" aria-hidden />
          {t("take.added")}
        </p>
      )}
    </section>
  );
}
