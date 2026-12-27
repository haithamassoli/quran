import {
  ChevronDown,
  ChevronLeft,
  Layers2,
  LayoutGrid,
  Medal,
  Mic,
  Shuffle,
  TriangleAlert,
} from "lucide-react";
import { type ReactNode, useState } from "react";
import { formatNumber } from "@/lib/format";
import { hifzJuzRequest, hifzQuickRequest, hifzSurahRequest } from "@/lib/quran";
import { NumberField } from "../practice/fields";
import { Segmented } from "../segmented";
import type { Catalog } from "../types";
import type { HifzRecord, QuestionKind, Request, Test, TestKind } from "./model";
import { Lead, Numbers, Row, Rows, Section } from "./parts";
import { allUnits, juzs, pagesOfJuz } from "./store";
import { useWords, type Words } from "./words";

/** Who listens to an exam and stops the reader. */
export type Examiner = "app" | "person";
/** A test about to be taken. [marking]: an exam's, in hundredths of a mark. */
export interface Setup {
  kind: TestKind;
  title: string;
  request: Request;
  marking?: { prompt: number; opening: number };
  examiner?: Examiner;
}
/** The tests that ask what they are about before they begin. */
export type SetupKind = Exclude<TestKind, "quick" | "placement">;

export const juzTest = (juz: number, { t }: Words): Setup => ({
  kind: "juz",
  title: t("testJuz", { juz: formatNumber(juz) }),
  request: JSON.parse(hifzJuzRequest(juz)),
});
/** Of the kind of a juz: the apps from before there were such could not read a record with another. */
const surahTest = (surah: number, words: Words): Setup => ({
  kind: "juz",
  title: words.t("testSurah", { surah: words.surah(surah) }),
  request: JSON.parse(hifzSurahRequest(surah)),
});

/** What a score is worth at a glance: the colours of the strengths, by the same bounds as a good and a fair page. */
const worth = (score: number) => (score >= 85 ? "strong" : score >= 60 ? "fair" : "weak");
/** Each way in has a picture of its own, for a reader who goes by those. */
const Tile = ({ children }: { children: ReactNode }) => (
  <span className="hifz-tile small" aria-hidden>
    {children}
  </span>
);

/**
 * Three ways in for every reader, a short one in one tap first, then the rest behind one row, and what came of the
 * earlier tests.
 */
export function Tests({
  catalog,
  record,
  today,
  weak,
  start,
  setup,
  review,
  similar,
  add,
  show,
}: {
  catalog: Catalog;
  record: HifzRecord;
  today: number;
  /** Ayahs in the drill of the weak spots. */
  weak: number;
  start: (setup: Setup) => void;
  setup: (kind: SetupKind) => void;
  review: () => void;
  /** Opens «متشابهات محفوظي», for a reader who memorized something. */
  similar?: () => void;
  /** Opens what is memorized: without any there is nothing to test. */
  add: () => void;
  show: (test: Test) => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const { quiet } = record.plan;
  const [more, setMore] = useState(false);
  return (
    <div className="grid items-start gap-4 @3xl:grid-cols-2">
      {record.units.length ? (
        <div className="space-y-2">
          <button
            type="button"
            className="hifz-quick"
            onClick={() =>
              start({
                kind: "quick",
                title: t("test.quick"),
                request: JSON.parse(hifzQuickRequest()),
              })
            }
          >
            <span>
              <Mic className="size-8" aria-hidden />
            </span>
            <span className="min-w-0 flex-1">
              <span className="block text-2xl leading-snug font-bold">{t("test.quick")}</span>
              <span className="block opacity-85">{t("testHint.quick")}</span>
            </span>
            <ChevronLeft className="size-6 shrink-0 ltr:rotate-180" aria-hidden />
          </button>
          <Rows>
            <Row
              start={
                <Tile>
                  <LayoutGrid />
                </Tile>
              }
              title={t("test.juz")}
              detail={t("testHint.juz")}
              end={<Lead />}
              onClick={() => setup("juz")}
            />
            <Row
              start={
                <Tile>
                  <TriangleAlert />
                </Tile>
              }
              title={t("test.weak")}
              detail={t(weak ? "testHint.weak" : "noWeak")}
              end={
                <>
                  {weak > 0 && !quiet && (
                    <span className="hifz-when" data-strength="weak">
                      {t("ayahCount", n(weak))}
                    </span>
                  )}
                  <Lead />
                </>
              }
              onClick={review}
            />
          </Rows>
          <Rows>
            <button
              type="button"
              className="hifz-row"
              aria-expanded={more}
              onClick={() => setMore(!more)}
            >
              <span className="min-w-0 flex-1">
                <span className="block font-medium">{t("moreTests")}</span>
                {!more && (
                  <span className="block text-sm text-muted-foreground">{t("moreTestsHint")}</span>
                )}
              </span>
              <ChevronDown className="hifz-turn size-5 text-muted-foreground" aria-hidden />
            </button>
            {more && (
              <>
                <Row
                  start={
                    <Tile>
                      <Medal />
                    </Tile>
                  }
                  title={t("test.exam")}
                  detail={t("testHint.exam")}
                  end={<Lead />}
                  onClick={() => setup("exam")}
                />
                {similar && (
                  <Row
                    start={
                      <Tile>
                        <Layers2 />
                      </Tile>
                    }
                    title={t("screen.similar")}
                    detail={t("similarHint")}
                    end={<Lead />}
                    onClick={similar}
                  />
                )}
                <Row
                  start={
                    <Tile>
                      <Shuffle />
                    </Tile>
                  }
                  title={t("test.practice")}
                  detail={t("testHint.practice")}
                  end={<Lead />}
                  onClick={() => setup("practice")}
                />
              </>
            )}
          </Rows>
        </div>
      ) : (
        <div className="hifz-card space-y-3">
          <p className="font-semibold">{t("testNeedsKnown")}</p>
          <button type="button" className="primary-btn hifz-main w-full" onClick={add}>
            {t("addKnown")}
          </button>
        </div>
      )}
      <Section title={t("history")}>
        {record.tests.length ? (
          <Rows>
            {record.tests.slice(0, 20).map((test) => (
              <Row
                key={test.at}
                start={
                  !quiet && (
                    <span className="hifz-score" data-strength={worth(test.score)}>
                      {formatNumber(test.score)}
                    </span>
                  )
                }
                title={
                  // Everything, and a juz or a surah: each is named by one of the two alone.
                  test.kind === "quick"
                    ? t("test.quick")
                    : test.kind === "juz"
                      ? words.scope(test)
                      : `${t(`test.${test.kind}`)} · ${words.scope(test)}`
                }
                detail={`${words.day(test.day, today)}، ${t("questions", n(test.asked))}`}
                end={<Lead />}
                onClick={() => show(test)}
              />
            ))}
          </Rows>
        ) : (
          <p className="px-1 text-sm text-muted-foreground">{t("noHistory")}</p>
        )}
      </Section>
    </div>
  );
}

/** One tap on a juz or a surah starts its test. Only those the reader knows something of are there. */
export function TestPick({
  catalog,
  record,
  start,
}: {
  catalog: Catalog;
  record: HifzRecord;
  start: (setup: Setup) => void;
}) {
  const words = useWords(catalog);
  const { t } = words;
  const [by, setBy] = useState<"juz" | "surah">("juz");
  const known = record.units.flatMap(({ id }) => allUnits()[id] ?? []);
  const surahs = [...new Set(known.map(({ surah }) => surah))];
  const parts = juzs.filter((juz) => {
    const [first, last] = pagesOfJuz(juz);
    return known.some(({ page }) => page >= first && page <= last);
  });
  return (
    <>
      <Segmented
        label={t("whichTest")}
        className="plan-tabs"
        value={by}
        choices={(["juz", "surah"] as const).map((value) => ({
          value,
          label: t(`by.${value}`),
        }))}
        onChange={setBy}
      />
      <p className="px-1 text-muted-foreground">{t("pickHint")}</p>
      <div className="hifz-cells" data-by={by}>
        {by === "juz"
          ? parts.map((juz) => (
              <button
                key={juz}
                type="button"
                aria-label={t("juz", { number: formatNumber(juz) })}
                onClick={() => start(juzTest(juz, words))}
              >
                {formatNumber(juz)}
              </button>
            ))
          : surahs.map((surah) => (
              <button key={surah} type="button" onClick={() => start(surahTest(surah, words))}>
                {words.surah(surah)}
              </button>
            ))}
      </div>
    </>
  );
}

const kinds: QuestionKind[] = [
  "continue",
  "complete",
  "previous",
  "first",
  "join",
  "surahs",
  "order",
  "place",
  "similar",
];

const juzOfPage = (page: number) => juzs.find((juz) => page <= pagesOfJuz(juz)[1]) ?? 30;

/** What an exam or a practice is about, before its first question. */
export function TestSetup({
  catalog,
  kind,
  record,
  start,
}: {
  catalog: Catalog;
  kind: Exclude<SetupKind, "juz">;
  record: HifzRecord;
  start: (setup: Setup) => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const exam = kind === "exam";
  // By pages: a goal can begin and end within a juz, and keeps doing so until the reader picks another.
  const [[firstPage, lastPage], setPages] = useState<[number, number]>(() => {
    const pages = record.units.map(({ id }) => allUnits()[id]?.page ?? 1);
    const { goal } = record.plan;
    return goal
      ? [goal.firstPage, goal.lastPage]
      : [Math.min(604, ...pages), Math.max(1, ...pages)];
  });
  const from = juzOfPage(firstPage);
  const to = juzOfPage(lastPage);
  const [examiner, setExaminer] = useState<Examiner>("app");
  const [count, setCount] = useState(5);
  const [lines, setLines] = useState(exam ? 15 : 3);
  const [prompt, setPrompt] = useState(50);
  const [opening, setOpening] = useState(100);
  const [asked, setAsked] = useState<QuestionKind[]>(["join", "similar", "order"]);
  const title = t(`test.${kind}`);
  const request = { firstPage, lastPage, count, lines };
  const mark = (value: number) => t(`mark.${String(value) as "25"}`);
  return (
    <>
      {exam && (
        <div className="hifz-field">
          <p className="font-semibold">{t("examiner")}</p>
          <Segmented
            label={t("examiner")}
            value={examiner}
            choices={(["app", "person"] as const).map((value) => ({
              value,
              label: t(`examinerIs.${value}`),
            }))}
            onChange={setExaminer}
          />
          <p className="text-sm text-muted-foreground">{t(`examinerHint.${examiner}`)}</p>
        </div>
      )}
      {!exam && (
        <fieldset className="hifz-field">
          <legend className="sr-only">{t("whichKinds")}</legend>
          <p className="font-semibold" aria-hidden>
            {t("whichKinds")}
          </p>
          <div className="flex flex-wrap gap-2">
            {kinds.map((id) => (
              <button
                key={id}
                type="button"
                className="hifz-chip"
                aria-pressed={asked.includes(id)}
                onClick={() => setAsked(kinds.filter((k) => asked.includes(k) !== (k === id)))}
              >
                {t(`kind.${id}`)}
              </button>
            ))}
          </div>
        </fieldset>
      )}
      <div className="hifz-field">
        <NumberField
          label={t("fromJuz")}
          max={30}
          value={from}
          onChange={(juz) => {
            const [first, last] = pagesOfJuz(juz);
            setPages([first, juz > to ? last : lastPage]);
          }}
        />
        <NumberField
          label={t("toJuz")}
          min={from}
          max={30}
          value={to}
          onChange={(juz) => setPages([firstPage, pagesOfJuz(juz)[1]])}
        />
      </div>
      <div className="hifz-field">
        <p className="font-semibold">{t("howMany")}</p>
        <Numbers label={t("howMany")} value={count} choices={[5, 10, 15, 20]} onChange={setCount} />
        {(exam || asked.some((id) => id === "continue" || id === "first")) && (
          <>
            <p className="font-semibold">{t("howLong")}</p>
            <Numbers
              label={t("howLong")}
              value={lines}
              choices={[3, 5, 10, 15]}
              name={(value) => (value === 15 ? t("amount.page") : t("lines", n(value)))}
              onChange={setLines}
            />
          </>
        )}
      </div>
      {exam && (
        <div className="hifz-field">
          <p className="font-semibold">{t("markPrompt")}</p>
          <Numbers
            label={t("markPrompt")}
            value={prompt}
            choices={[25, 50, 100]}
            name={mark}
            onChange={setPrompt}
          />
          <p className="font-semibold">{t("markOpening")}</p>
          <Numbers
            label={t("markOpening")}
            value={opening}
            choices={[50, 100, 200]}
            name={mark}
            onChange={setOpening}
          />
        </div>
      )}
      <div className="plan-foot">
        <button
          type="button"
          className="primary-btn hifz-main flex-1"
          disabled={!exam && !asked.length}
          onClick={() =>
            start(
              exam
                ? {
                    kind,
                    title,
                    // As an examiner picks: from anywhere, not from where the reader is weak.
                    request: { ...request, kinds: ["continue"], leaning: false },
                    marking: { prompt, opening },
                    examiner,
                  }
                : { kind, title, request: { ...request, kinds: asked } },
            )
          }
        >
          {t("startTest")}
        </button>
      </div>
    </>
  );
}
