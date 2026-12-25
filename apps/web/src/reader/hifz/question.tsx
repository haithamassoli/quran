import type { MemorizationPassage } from "@tilawa/core";
import { ArrowLeft, Check, Mic, Minus, Plus, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useMemo, useState } from "react";
import { formatNumber } from "@/lib/format";
import { hifzPlacement, readsLike, repeatsOf } from "@/lib/quran";
import { readData } from "../data";
import { Retry } from "../pages";
import { Guided } from "../practice/guided";
import { Excerpt, Rules, Source } from "../similar/card";
import { loadTable, type SimilarCard, type SimilarTable, tableOf } from "../similar/table";
import type { Ayah, Catalog, GoTo } from "../types";
import type { Answer, Grade, Question, Request, Test } from "./model";
import { grades } from "./model";
import { testPairs } from "./pairs";
import { GradeChoice, Row, Rows, Section, StrengthIcon } from "./parts";
import {
  juzs,
  pagesOfJuz,
  scoreTest,
  unitOfAyah,
  unitsOfPages,
  type useHifz,
  useKeepTest,
} from "./store";
import type { Setup } from "./tests";
import { useWords } from "./words";

type Hifz = ReturnType<typeof useHifz>;
const AYAHS = 6236;

/**
 * The ayahs of the whole Quran, which every question is picked from; the rest of «حفظي» does without them. With them
 * comes the table of similar passages when the questions are [similar] ones: they are asked without it too.
 */
function useAyahs(similar: boolean) {
  const [data, setData] = useState<{ rows: Ayah[]; table?: SimilarTable }>();
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    if (failed || data) return;
    const controller = new AbortController();
    const book = similar ? loadTable().catch(() => undefined) : undefined;
    Promise.all([readData<Ayah[]>("lookup", controller.signal), book]).then(
      ([rows, book]) => {
        if (!controller.signal.aborted) setData({ rows, table: book && tableOf(book, rows) });
      },
      () => {
        if (!controller.signal.aborted) setFailed(true);
      },
    );
    return () => controller.abort();
  }, [failed, data, similar]);
  return { data, failed, retry: () => setFailed(false) };
}

/** [children] once the ayahs are here, or why there are none. */
export function WithAyahs({
  similar = false,
  children,
}: {
  similar?: boolean;
  children: (rows: Ayah[], table?: SimilarTable) => ReactNode;
}) {
  const { data, failed, retry } = useAyahs(similar);
  const t = useTranslations("Hifz");
  if (failed)
    return (
      <div className="py-8 text-center">
        <p className="mb-2">{t("noText")}</p>
        <Retry retry={retry} />
      </div>
    );
  if (!data)
    return (
      <p role="status" className="p-4">
        {t("loading")}
      </p>
    );
  return children(data.rows, data.table);
}

function deckOf({ book }: Hifz, request: Request, rows: Ayah[], table?: SimilarTable): Question[] {
  if (rows.length !== AYAHS) return [];
  return JSON.parse(
    book.deck(
      JSON.stringify(request),
      rows.map((row) => row.text),
      table?.book,
    ),
  );
}

/**
 * The words an ayah is begun with: enough to know it by, and never all of them. «فَإِذَا» alone begins too many to be
 * a question.
 */
function opening(text: string, kind: Question["kind"]) {
  const words = text.trim().split(" ");
  const shown = Math.min(kind === "complete" ? 3 : 5, Math.floor((words.length + 1) / 2));
  return `${words.slice(0, shown).join(" ")} …`;
}

function Counter({
  label,
  value,
  onChange,
}: {
  label: string;
  value: number;
  onChange: (value: number) => void;
}) {
  const t = useTranslations("Hifz");
  return (
    <div className="flex items-center justify-between gap-2">
      <span>{label}</span>
      <span className="flex items-center gap-1">
        <button
          type="button"
          className="icon-btn tonal"
          aria-label={t("less", { label })}
          disabled={!value}
          onClick={() => onChange(value - 1)}
        >
          <Minus aria-hidden />
        </button>
        <output className="w-8 text-center font-semibold">{formatNumber(value)}</output>
        <button
          type="button"
          className="icon-btn tonal"
          aria-label={t("more", { label })}
          onClick={() => onChange(value + 1)}
        >
          <Plus aria-hidden />
        </button>
      </span>
    </div>
  );
}

/** The two places of a similar question, unless their excerpts read the same: then only the whole ayahs differ. */
function cardOf(table: SimilarTable | undefined, first: number, second: number) {
  const card = table?.pair(first, second);
  const [a, b] = card?.places.map(({ words }) => words.map(({ text }) => text).join(" ")) ?? [];
  return a !== undefined && b !== undefined && !readsLike(a, b) ? card : undefined;
}

const toldClass = "flex items-center justify-center gap-2 [&>svg]:size-5";
/** The two similar ayahs of a question once it is answered, the one asked about first, with what tells them apart. */
function Told({ card, name }: { card: SimilarCard; name: (key: number) => string }) {
  return card.places.map((place) => (
    <div key={place.key} className="hifz-paper settles">
      <p className="hifz-where">{name(place.key)}</p>
      <p className="hifz-ayah">
        <Excerpt place={place} />
      </p>
    </div>
  ));
}

/** One question, from what it asks to the answer the reader gives of it. */
function Ask({
  catalog,
  question,
  rows,
  table,
  lines,
  exam,
  last: final,
  answer,
}: {
  catalog: Catalog;
  question: Question;
  rows: Ayah[];
  table?: SimilarTable;
  lines: number;
  exam: boolean;
  /** The one after which there is only the result. */
  last?: boolean;
  answer: (answer: Answer) => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const { kind, ayah, first, last, options } = question;
  const [revealed, reveal] = useState(false);
  const [picked, pick] = useState<number[]>([]);
  const [prompts, setPrompts] = useState(0);
  const [openings, setOpenings] = useState(0);
  const [range, setRange] = useState<MemorizationPassage>();
  const [pair] = useState(() => (Math.random() < 0.5 ? [first, ayah] : [ayah, first]));
  const row = rows[ayah];
  const start = rows[first];
  const end = rows[last];
  const card = useMemo(
    () => (kind === "similar" && start && row ? cardOf(table, start.key, row.key) : undefined),
    [kind, table, start, row],
  );
  // What the two share, to go on from as the one asked about does.
  const cue = useMemo(
    () => (card && start && row ? table?.cue(start.key, row.key) : undefined),
    [card, table, start, row],
  );
  // Two ayahs that read the same cannot be told apart by looking: the other places are answered from memory, and any
  // of them is right.
  const repeats = useMemo(
    () =>
      kind === "similar" && start && row && readsLike(start.text, row.text)
        ? repeatsOf(
            ayah,
            rows.map(({ text }) => text),
          ).flatMap((index) => rows[index] ?? [])
        : [],
    [kind, start, row, ayah, rows],
  );
  const same = repeats.length > 0;
  if (!row || !start || !end) return null;
  const where = ({ surah, ayah }: Pick<Ayah, "surah" | "ayah">) =>
    `${words.surah(surah)} ${formatNumber(ayah)}`;
  const choosing = kind === "order" || kind === "place" || (kind === "similar" && !cue && !same);
  const right =
    kind === "order"
      ? picked.every((index, i) => index === first + i)
      : kind === "place"
        ? picked[0] === row.surah
        : picked[0] === first;
  const before = cue
    ? cue.before === undefined
      ? undefined
      : rows[cue.before]
    : start.ayah > 1
      ? rows[first - 1]
      : undefined;
  const rule = card?.notes.find(({ rule }) => rule)?.rule;
  const finish = (grade: Grade) => answer({ question, grade, prompts, openings });

  const title =
    kind === "first"
      ? t("ask.first", { page: formatNumber(start.page) })
      : kind === "continue"
        ? t("ask.continue", { lines: t("lines", n(lines)) })
        : cue
          ? before
            ? t("ask.goOnAfter", { surah: words.surah(start.surah) })
            : t("ask.goOn", { surah: words.surah(start.surah) })
          : same
            ? t(repeats.length > 1 ? "ask.sameAll" : "ask.same")
            : t(`ask.${kind}`);
  let shown: ReactNode;
  if (cue)
    shown = (!revealed || before) && (
      <>
        {before && <p className="hifz-ayah mb-2 text-xl! text-muted-foreground">{before.text}</p>}
        {!revealed && <p className="hifz-ayah">{cue.text} …</p>}
      </>
    );
  else if (kind === "similar" && !same)
    shown = (
      <>
        <p className="hifz-where">
          {before
            ? t("after", { where: where(before) })
            : t("opens", { surah: words.surah(start.surah) })}
        </p>
        {before && <p className="hifz-ayah">{before.text}</p>}
      </>
    );
  else if (kind !== "order" && kind !== "first")
    shown = (
      <>
        {kind !== "place" && <p className="hifz-where">{where(row)}</p>}
        <p className="hifz-ayah">
          {kind === "continue" || kind === "complete" ? opening(row.text, kind) : row.text}
        </p>
      </>
    );

  return (
    <>
      <div className="flex-1 space-y-3">
        <h3 className="text-2xl leading-snug font-bold">{title}</h3>
        {shown && <div className="hifz-paper">{shown}</div>}
        {kind === "order" && (
          <div className="space-y-2">
            {options.map((index) => {
              const place = picked.indexOf(index);
              const correct = index - first;
              return (
                <button
                  key={index}
                  type="button"
                  className="hifz-option"
                  disabled={revealed}
                  aria-pressed={place >= 0}
                  data-right={revealed ? String(place === correct) : undefined}
                  onClick={() => pick(place >= 0 ? picked.slice(0, place) : [...picked, index])}
                >
                  <span className="hifz-score">
                    {revealed
                      ? formatNumber(correct + 1)
                      : place >= 0
                        ? formatNumber(place + 1)
                        : ""}
                  </span>
                  <span className="hifz-ayah min-w-0 flex-1 text-start">{rows[index]?.text}</span>
                </button>
              );
            })}
          </div>
        )}
        {kind === "place" && (
          <div className="grid grid-cols-2 gap-2">
            {options.map((surah) => (
              <button
                key={surah}
                type="button"
                className="hifz-option justify-center font-semibold"
                disabled={revealed}
                aria-pressed={picked[0] === surah}
                data-right={
                  revealed && (surah === row.surah || picked[0] === surah)
                    ? String(surah === row.surah)
                    : undefined
                }
                onClick={() => {
                  pick([surah]);
                  reveal(true);
                }}
              >
                {words.surah(surah)}
              </button>
            ))}
          </div>
        )}
        {kind === "similar" && choosing && (
          <div className="space-y-2">
            {pair.map((index) => {
              const option = rows[index];
              const excerpt = card?.places.find((place) => place.key === option?.key);
              return (
                option && (
                  <button
                    key={index}
                    type="button"
                    className="hifz-option flex-col"
                    disabled={revealed}
                    aria-pressed={picked[0] === index}
                    data-right={
                      revealed && (index === first || picked[0] === index)
                        ? String(index === first)
                        : undefined
                    }
                    onClick={() => {
                      pick([index]);
                      reveal(true);
                    }}
                  >
                    <span className="hifz-ayah text-start">
                      {excerpt ? <Excerpt place={excerpt} plain={!revealed} /> : option.text}
                    </span>
                    {revealed && <span className="hifz-where settles">{where(option)}</span>}
                  </button>
                )
              );
            })}
          </div>
        )}
        {revealed && cue && card && (
          <Told
            card={card}
            name={(key) => where({ surah: Math.floor(key / 1000), ayah: key % 1000 })}
          />
        )}
        {revealed && !choosing && !cue && (
          <div className="hifz-paper settles">
            <p className="hifz-where">
              {same
                ? repeats.map(where).join("، ")
                : first === last
                  ? where(start)
                  : `${where(start)}–${formatNumber(end.ayah)}`}
            </p>
            <p className="hifz-ayah">
              {rows.slice(first, last + 1).map((item) => (
                <span key={item.key}>
                  {item.text}
                  {!same && (
                    <>
                      {"\u00a0"}
                      <bdi className="hifz-number">({formatNumber(item.ayah)})</bdi>{" "}
                    </>
                  )}
                </span>
              ))}
            </p>
          </div>
        )}
        {revealed && choosing && (
          <p role="status" className="flex items-center gap-2 px-1 font-semibold">
            {right ? <Check aria-hidden /> : <X aria-hidden />}
            {t(right ? "correct" : "incorrect")}
            {kind === "place" && ` · ${where(row)}`}
          </p>
        )}
        {revealed && rule && (
          <div className="settles space-y-3">
            <div className="hifz-paper">
              <Rules rules={[rule]} />
            </div>
            <Source />
          </div>
        )}
        {!revealed && !choosing && (
          <p className="text-center text-muted-foreground">{t("reciteThen")}</p>
        )}
      </div>
      <div className="hifz-foot flex-col">
        {choosing ? (
          kind === "order" && !revealed ? (
            <button
              type="button"
              className="primary-btn hifz-main w-full"
              disabled={picked.length < options.length}
              onClick={() => reveal(true)}
            >
              {t("check")}
            </button>
          ) : (
            revealed && (
              <button
                type="button"
                className="primary-btn hifz-main w-full"
                onClick={() => finish(right ? "strong" : "lost")}
              >
                {t(final ? "lastQuestion" : "nextQuestion")}
              </button>
            )
          )
        ) : !revealed ? (
          <>
            <button
              type="button"
              className="primary-btn hifz-main w-full"
              onClick={() => reveal(true)}
            >
              {t("reveal")}
            </button>
            {/* A take is of one surah, and of whole ayahs. */}
            {start.surah === end.surah && !cue && !same && (
              <button
                type="button"
                className="pill tonal hifz-main w-full"
                onClick={() =>
                  setRange({ surah: start.surah, fromAyah: start.ayah, toAyah: end.ayah })
                }
              >
                <Mic aria-hidden />
                {t("recite")}
              </button>
            )}
          </>
        ) : exam ? (
          <>
            <Counter label={t("prompts")} value={prompts} onChange={setPrompts} />
            <Counter label={t("openings")} value={openings} onChange={setOpenings} />
            <div className="flex gap-2">
              <button
                type="button"
                className="primary-btn hifz-main flex-1"
                onClick={() => finish("strong")}
              >
                {t(final ? "lastQuestion" : "nextQuestion")}
              </button>
              <button type="button" className="pill tonal hifz-main" onClick={() => finish("lost")}>
                {t("gaveUp")}
              </button>
            </div>
          </>
        ) : cue ? (
          <fieldset className="hifz-choices grades">
            <legend className="sr-only">{t("howWasIt")}</legend>
            <button
              type="button"
              className={toldClass}
              data-strength="strong"
              onClick={() => finish("strong")}
            >
              <StrengthIcon strength="strong" />
              {t("toldApart")}
            </button>
            <button
              type="button"
              className={toldClass}
              data-strength="fair"
              onClick={() => finish("weak")}
            >
              <StrengthIcon strength="fair" />
              {t("mixedThem")}
            </button>
          </fieldset>
        ) : (
          <GradeChoice
            label={t("howWasIt")}
            name={(grade) => t(grade === "lost" ? "gaveUp" : `grade.${grade}`)}
            onChange={finish}
          />
        )}
      </div>
      {range && (
        <Guided rows={rows} range={range} catalog={catalog} close={() => setRange(undefined)} />
      )}
    </>
  );
}

function Steps({ at, total, label }: { at: number; total: number; label: string }) {
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={total}
      aria-valuenow={at}
      className="hifz-steps"
    >
      {Array.from({ length: total }, (_, i) => (
        // biome-ignore lint/suspicious/noArrayIndexKey: the steps are their places, and never move
        <i key={i} data-done={i < at ? "" : undefined} />
      ))}
    </div>
  );
}

/** What came of a test, just taken or an old one. */
export function Result({
  catalog,
  test,
  quiet,
  open,
  children,
}: {
  catalog: Catalog;
  test: Test;
  quiet: boolean;
  open: GoTo;
  children?: ReactNode;
}) {
  const words = useWords(catalog);
  const { t } = words;
  return (
    <>
      <section className="hifz-hero settles text-center">
        {quiet ? (
          <h3 className="py-4 text-2xl font-bold">{t("testDone")}</h3>
        ) : (
          <>
            <p className="text-5xl leading-tight font-bold">{formatNumber(test.score)}</p>
            <h3 className="text-lg">
              {t("rightOf", { right: formatNumber(test.right), asked: formatNumber(test.asked) })}
            </h3>
          </>
        )}
      </section>
      <div className="flex-1">
        {test.missed.length ? (
          <Section title={t("missed")}>
            <Rows>
              {test.missed.map((id) => {
                const [surah = 1, ayah = 1] = id.split(":").map(Number);
                const page = unitOfAyah(surah, ayah)?.page ?? 1;
                return (
                  <Row
                    key={id}
                    title={`${words.surah(surah)} ${formatNumber(ayah)}`}
                    detail={t("page", { number: formatNumber(page) })}
                    end={
                      <ArrowLeft
                        className="size-5 shrink-0 text-muted-foreground ltr:rotate-180"
                        aria-hidden
                      />
                    }
                    onClick={() => open(page, surah * 1000 + ayah)}
                  />
                );
              })}
            </Rows>
          </Section>
        ) : (
          <p className="text-center text-muted-foreground">{t("noneMissed")}</p>
        )}
      </div>
      {children && <div className="hifz-foot">{children}</div>}
    </>
  );
}

/** A test from its first question to its result, which the record keeps. */
export function TestRun({
  catalog,
  rows,
  table,
  setup: { kind, request, marking },
  hifz,
  open,
  close,
}: {
  catalog: Catalog;
  rows: Ayah[];
  table?: SimilarTable;
  setup: Setup;
  hifz: Hifz;
  open: GoTo;
  close: () => void;
}) {
  const { t } = useWords(catalog);
  const keepTest = useKeepTest();
  const [deck] = useState(() => deckOf(hifz, request, rows, table));
  const [answers, setAnswers] = useState<Answer[]>([]);
  const [test, setTest] = useState<Test>();
  const question = deck[answers.length];
  if (test)
    return (
      <Result catalog={catalog} test={test} quiet={hifz.record.plan.quiet} open={open}>
        <button type="button" className="primary-btn hifz-main flex-1" onClick={close}>
          {t("finish")}
        </button>
      </Result>
    );
  if (!question)
    return <p className="px-1 py-4">{t(rows.length === AYAHS ? "noQuestions" : "noText")}</p>;
  const label = t("questionOf", {
    at: formatNumber(answers.length + 1),
    total: formatNumber(deck.length),
  });
  return (
    <>
      <Steps at={answers.length + 1} total={deck.length} label={label} />
      <p className="text-sm text-muted-foreground" aria-live="polite">
        {label}
      </p>
      <Ask
        key={answers.length}
        catalog={catalog}
        question={question}
        rows={rows}
        table={table}
        lines={request.lines ?? 3}
        exam={kind === "exam"}
        last={answers.length + 1 === deck.length}
        answer={(answer) => {
          const next = [...answers, answer];
          setAnswers(next);
          if (next.length < deck.length) return;
          const test = scoreTest(kind, request, next, marking);
          keepTest(test, ...testPairs(test.at, next));
          setTest(test);
        }}
      />
    </>
  );
}

/** «لا أدري» made sure of: a few questions about each juz, as many as it takes to tell (`hifzPlacement`). */
export function Placement({
  catalog,
  rows,
  hifz,
  close,
}: {
  catalog: Catalog;
  rows: Ayah[];
  hifz: Hifz;
  close: () => void;
}) {
  const words = useWords(catalog);
  const { t } = words;
  const keepTest = useKeepTest();
  const untested = (juz: number) => {
    const pages = unitsOfPages(...pagesOfJuz(juz));
    return hifz.record.units
      .filter(
        ({ id, base, results }) =>
          !results.length && base.strength === "untested" && pages.some((unit) => unit.id === id),
      )
      .map(({ id }) => id);
  };
  const [queue] = useState(() => juzs.filter((juz) => untested(juz).length));
  const [at, setAt] = useState(0);
  const [found, setFound] = useState<Grade | "unsure">();
  const juz = queue[at];
  const request = (juz: number): Request => {
    const [firstPage, lastPage] = pagesOfJuz(juz);
    return { firstPage, lastPage, kinds: ["continue"], count: 10, leaning: false };
  };
  const deckFor = (juz?: number) => {
    const deck = juz ? deckOf(hifz, request(juz), rows) : [];
    // Two rounds, each spread over the whole juz: the second is asked only when the first does not settle it.
    return [...deck.filter((_, i) => i % 2 === 0), ...deck.filter((_, i) => i % 2)];
  };
  const [deck, setDeck] = useState(() => deckFor(juz));
  const [answers, setAnswers] = useState<Answer[]>([]);
  const question = deck[answers.length];
  if (!juz) return <p className="px-1 py-4">{t("allTested")}</p>;
  const name = t("juz", { number: formatNumber(juz) });
  if (found) {
    const next = queue[at + 1];
    return (
      <>
        <section className="hifz-hero settles flex-1 content-center text-center">
          <p>{name}</p>
          <h3 className="text-3xl font-bold">
            {found === "unsure" ? t("unsure") : words.strength(found)}
          </h3>
          <p className="mt-1">{t(found === "unsure" ? "unsureHint" : `found.${found}`)}</p>
        </section>
        <div className="hifz-foot flex-col">
          {next && (
            <button
              type="button"
              className="primary-btn hifz-main w-full"
              onClick={() => {
                setAt(at + 1);
                setDeck(deckFor(next));
                setAnswers([]);
                setFound(undefined);
              }}
            >
              {t("testNext", { juz: formatNumber(next) })}
            </button>
          )}
          <button
            type="button"
            className={`${next ? "pill tonal" : "primary-btn"} hifz-main w-full`}
            onClick={close}
          >
            {t(next ? "enough" : "finish")}
          </button>
        </div>
      </>
    );
  }
  if (!question)
    return <p className="px-1 py-4">{t(rows.length === AYAHS ? "noQuestions" : "noText")}</p>;
  // The second round shows as steps of its own only once it is needed.
  const round = answers.length < 5 ? Math.min(5, deck.length) : deck.length;
  const label = t("questionOf", {
    at: formatNumber(answers.length + 1),
    total: formatNumber(round),
  });
  return (
    <>
      <Steps at={answers.length + 1} total={round} label={label} />
      <p className="text-sm text-muted-foreground" aria-live="polite">
        {name} · {label}
      </p>
      <Ask
        key={`${juz}-${answers.length}`}
        catalog={catalog}
        question={question}
        rows={rows}
        lines={3}
        exam={false}
        answer={(answer) => {
          const next = [...answers, answer];
          const right = next.filter(({ grade }) => grades.indexOf(grade) < 2).length;
          const grade = hifzPlacement(right, next.length) as Grade | null | undefined;
          setAnswers(next);
          if (!grade && next.length < deck.length) return;
          const test = scoreTest("placement", request(juz), next);
          // The juz first, then what was missed in it: placing it says nothing of a single ayah.
          if (grade) keepTest(test, { type: "place", units: untested(juz), grade });
          else keepTest(test);
          setFound(grade ?? "unsure");
        }}
      />
    </>
  );
}
