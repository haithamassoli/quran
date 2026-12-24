import { BookOpen, Mic, Trash2 } from "lucide-react";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import type { Catalog, GoTo } from "../types";
import { type Command, type Grade, grades, pageLook, type Strength } from "./model";
import { Choices, Rows, Section, StrengthIcon } from "./parts";
import { juzs, pagesOfJuz, unitOfAyah, unitsOfPages, type useHifz } from "./store";
import { useWords, type Words } from "./words";

type Hifz = ReturnType<typeof useHifz>;
const shown = ["strong", "fair", "weak", "lost", "untested"] as const satisfies Strength[];

/** What the colours mean, by the shapes of the small map or the [signs] of the large cells. */
function Legend({ words, signs }: { words: Words; signs?: boolean }) {
  return (
    <ul className="hifz-legend">
      {shown.map((strength) => (
        <li key={strength}>
          {signs ? (
            <i className="hifz-sign" data-strength={strength} aria-hidden>
              <StrengthIcon strength={strength} />
            </i>
          ) : (
            <i className="hifz-dot" data-strength={strength} aria-hidden />
          )}
          {words.strength(strength)}
        </li>
      ))}
    </ul>
  );
}

export function Progress({
  catalog,
  hifz: { view, record, today },
  openJuz,
  open,
  compare,
}: {
  catalog: Catalog;
  hifz: Hifz;
  openJuz: (juz: number) => void;
  open: GoTo;
  /** The ayahs like this one, side by side. */
  compare: (page: number, key: number) => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const { totals, pages, spots } = view;
  const { quiet } = record.plan;
  const [test] = record.tests;
  return (
    <div className="grid items-start gap-4 @3xl:grid-cols-2">
      <div className="space-y-4">
        <section className="hifz-hero">
          <h3 className="text-3xl leading-tight font-bold">
            {quiet ? t("known") : t("pages", n(totals.known))}
          </h3>
          {totals.roundDays > 0 && <p>{t("round", n(totals.roundDays))}</p>}
          {totals.known > 0 && (
            <>
              <div className="hifz-bar" aria-hidden>
                {shown.map(
                  (strength) =>
                    totals[strength] > 0 && (
                      <i
                        key={strength}
                        data-strength={strength}
                        style={{ flexGrow: totals[strength] }}
                      />
                    ),
                )}
              </div>
              <ul className="mt-2.5 flex flex-wrap gap-x-3.5 gap-y-1 text-sm">
                {shown.map(
                  (strength) =>
                    totals[strength] > 0 && (
                      <li key={strength} className="flex items-center gap-1.5">
                        <i className="hifz-key" data-strength={strength} aria-hidden />
                        {words.strength(strength)}
                        {!quiet && ` ${formatNumber(totals[strength])}`}
                      </li>
                    ),
                )}
              </ul>
            </>
          )}
        </section>
        {!quiet && (
          <div className="grid grid-cols-2 gap-2">
            <div className="hifz-card">
              <p className="text-2xl font-bold">
                {view.activeDays ? t("days", n(view.activeDays)) : "—"}
              </p>
              <p className="text-sm text-muted-foreground">{t("activeDays")}</p>
            </div>
            <div className="hifz-card">
              <p className="text-2xl font-bold">
                {test ? t("percent", { score: formatNumber(test.score) }) : "—"}
              </p>
              <p className="text-sm text-muted-foreground">
                {test ? t("lastTest", { scope: words.scope(test) }) : t("noTest")}
              </p>
            </div>
          </div>
        )}
        {spots.length > 0 && (
          <Section title={t("spots")}>
            <Rows>
              {spots.map(({ surah, ayah, times, last }) => {
                const page = unitOfAyah(surah, ayah)?.page ?? 1;
                const key = surah * 1000 + ayah;
                const name = `${words.surah(surah)} ${formatNumber(ayah)}`;
                return (
                  <div key={key} className="hifz-row">
                    <button
                      type="button"
                      className="min-h-11 min-w-0 flex-1 text-start"
                      onClick={() => open(page, key)}
                    >
                      <span className="block font-medium">{name}</span>
                      <span className="block text-sm text-muted-foreground">
                        {!quiet && `${t("times", n(times))} · `}
                        {t("lastTime", { day: words.day(last, today) })}
                      </span>
                    </button>
                    <button
                      type="button"
                      className="pill tonal text-sm"
                      aria-label={t("compareOne", { ayah: name })}
                      onClick={() => compare(page, key)}
                    >
                      {t("compare")}
                    </button>
                  </div>
                );
              })}
            </Rows>
          </Section>
        )}
      </div>
      <Section title={t("map")}>
        <p className="mb-2 px-1 text-sm">{t("mapHint")}</p>
        <Legend words={words} />
        <div className="hifz-map">
          {juzs.map((juz) => {
            const [first, last] = pagesOfJuz(juz);
            const name = t("juz", { number: formatNumber(juz) });
            const known = view.juzs[juz - 1]?.known ?? 0;
            return (
              <button
                key={juz}
                type="button"
                aria-label={`${name}، ${
                  quiet
                    ? t(known ? "someKnown" : "noneKnown")
                    : t("pagesOf", {
                        known: formatNumber(known),
                        total: formatNumber(last - first + 1),
                      })
                }`}
                onClick={() => openJuz(juz)}
              >
                <span aria-hidden>{formatNumber(juz)}</span>
                {pages.slice(first - 1, last).map((code, i) => {
                  const look = pageLook(code);
                  return (
                    <i
                      // biome-ignore lint/suspicious/noArrayIndexKey: a page is its place in the juz, and never moves
                      key={first + i}
                      className="hifz-dot"
                      data-strength={look?.strength}
                      data-age={look?.age}
                    />
                  );
                })}
              </button>
            );
          })}
        </div>
      </Section>
    </div>
  );
}

/** The pages of one juz, large enough to press, and what is known of the chosen one. */
export function JuzPages({
  catalog,
  hifz,
  juz,
  open,
  recite,
}: {
  catalog: Catalog;
  hifz: Hifz;
  juz: number;
  open: GoTo;
  recite: (page: number) => void;
}) {
  const words = useWords(catalog);
  const { t } = words;
  const { view, record, today, send } = hifz;
  const [first, last] = pagesOfJuz(juz);
  const [page, choose] = useState(
    () => view.pages.findIndex((code, i) => code > 0 && i >= first - 1 && i < last) + 1 || first,
  );
  const units = unitsOfPages(page);
  const own = record.units.filter(({ id }) => units.some((unit) => unit.id === id));
  const strength = pageLook(view.pages[page - 1] ?? 0)?.strength;
  // What the reader said of it stands until a recitation tells more.
  const claim = strength === "untested" ? own.find(({ base }) => base.claim)?.base.claim : null;
  const recited = Math.max(
    ...own.map(({ base, results }) =>
      Math.max(base.last ?? -1, ...results.filter((r) => !r.probe).map((r) => r.day)),
    ),
    -1,
  );
  const heard = own.some(({ results }) => results.some((result) => !result.probe));
  const surahs = [...new Set(units.map(({ surah }) => words.surah(surah)))].join("، ");

  /** What was heard is corrected where it was recorded; the rest is only what the reader says of it. */
  function set(grade: Strength) {
    const commands: Command[] = [];
    for (const unit of units) {
      const mine = own.find(({ id }) => id === unit.id);
      const result = mine?.results.findLast(({ probe }) => !probe);
      if (mine && result && grade !== "untested") {
        const right = grade === "strong";
        commands.push({
          type: "recite",
          recitations: [
            {
              unit: unit.id,
              from: mine.from,
              to: mine.to,
              at: result.at,
              grade,
              faults: right ? 0 : result.faults,
              ayahs: right ? [] : result.ayahs,
            },
          ],
        });
      } else {
        if (mine?.results.length) commands.push({ type: "forget", units: [unit.id] });
        commands.push({
          type: "know",
          known: [{ unit: unit.id, strength: grade, from: mine?.from, to: mine?.to }],
        });
      }
    }
    send(...commands);
  }
  const choices: Strength[] = heard ? [...grades] : [...grades, "untested"];
  return (
    <>
      <Legend words={words} signs />
      <div role="radiogroup" aria-label={t("map")} className="page-map">
        {Array.from({ length: last - first + 1 }, (_, i) => first + i).map((number) => {
          const look = pageLook(view.pages[number - 1] ?? 0);
          return (
            <label
              key={number}
              className="page-cell"
              data-strength={look?.strength}
              data-age={look?.age}
            >
              <input
                type="radio"
                name="page-map"
                className="sr-only"
                aria-label={`${t("page", { number: formatNumber(number) })}، ${
                  look ? words.strength(look.strength) : t("notKnown")
                }`}
                checked={number === page}
                onChange={() => choose(number)}
              />
              {formatNumber(number)}
              {look && <StrengthIcon strength={look.strength} />}
            </label>
          );
        })}
      </div>
      <section className="hifz-card" aria-live="polite">
        <h3 className="text-lg font-semibold">
          {t("page", { number: formatNumber(page) })}، {surahs}
        </h3>
        <p className="mb-3 text-sm text-muted-foreground">
          {strength ? words.strength(strength) : t("notKnown")}
          {strength &&
            ` · ${
              recited < 0
                ? claim
                  ? t("claimed", { strength: t(`say.${claim}`) })
                  : t("neverRecited")
                : t("recited", { day: words.day(recited, today) })
            }`}
        </p>
        <Choices<Strength>
          className={heard ? "four" : "five"}
          label={t("setStrength")}
          choices={choices.map((value) => ({ value, label: t(`say.${value}`) }))}
          value={claim ?? strength}
          onChange={(value) => set(value as Grade | "untested")}
        />
        <div className="mt-3 flex flex-wrap gap-2">
          <button type="button" className="primary-btn" onClick={() => recite(page)}>
            <Mic aria-hidden />
            {t("recitePage")}
          </button>
          <button type="button" className="pill tonal" onClick={() => open(page)}>
            <BookOpen aria-hidden />
            {t("openPage")}
          </button>
          {own.length > 0 && (
            <button
              type="button"
              className="pill text-destructive"
              onClick={() => send({ type: "forget", units: own.map(({ id }) => id) })}
            >
              <Trash2 aria-hidden />
              {t("remove")}
            </button>
          )}
        </div>
      </section>
    </>
  );
}
