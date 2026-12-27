import { ArrowLeft, Check, Eye, Mic, Minus, Plus, RotateCcw, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useMemo, useState } from "react";
import { formatNumber } from "@/lib/format";
import { ayahCount, hifzPlacement, readsLike, repeatsOf } from "@/lib/quran";
import { readData } from "../data";
import { Retry } from "../pages";
import { Excerpt, placeName, Rules, Source } from "../similar/card";
import { pack } from "../similar/ids";
import { loadTable, type SimilarCard, type SimilarTable, tableOf } from "../similar/table";
import type { Ayah, Catalog, GoTo } from "../types";
import { useRead } from "../use-read";
import {
  AnswerIntro,
  HeardGrade,
  HeardLegend,
  ListeningAnswer,
  ListeningFoot,
  MarkedText,
  UnheardAnswer,
  useAnswer,
} from "./answer";
import { AnswerWords } from "./answer-take";
import type { Answer, Grade, Heard, Question, Request, Test } from "./model";
import { grades } from "./model";
import { testPairs } from "./pairs";
import { GradeChoice, Row, Rows, Section, StrengthIcon } from "./parts";
import {
  type Hifz,
  juzs,
  pageOfAyah,
  pagesOfJuz,
  scoreTest,
  unitsOfPages,
  useKeepTest,
} from "./store";
import type { Examiner, Setup } from "./tests";
import { useWords } from "./words";

/**
 * The ayahs of the whole Quran, which every question is picked from; the rest of «حفظي» does without them. With them
 * comes the table of similar passages when the questions are [similar] ones: they are asked without it too.
 */
async function readAyahs(similar: boolean, signal: AbortSignal) {
  const [rows, book] = await Promise.all([
    readData<Ayah[]>("texts/ayahs", signal),
    similar ? loadTable().catch(() => undefined) : undefined,
  ]);
  return { rows, table: book && tableOf(book, rows) };
}

/** [children] once the ayahs are here, or why there are none. */
export function WithAyahs({
  similar = false,
  children,
}: {
  similar?: boolean;
  children: (rows: Ayah[], table?: SimilarTable) => ReactNode;
}) {
  const { data, failed, retry } = useRead((signal) => readAyahs(similar, signal));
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
  if (rows.length !== ayahCount) return [];
  return JSON.parse(
    book.deck(
      JSON.stringify(request),
      rows.map((row) => row.text),
      table?.book,
    ),
  );
}

/** Those that show how the ayah begins and ask for the rest of it. */
const opens = (kind: Question["kind"]) => kind === "continue" || kind === "complete";
/**
 * The words an ayah is begun with: enough to know it by, and never all of them. «فَإِذَا» alone begins too many to be
 * a question.
 */
function opening(text: string, kind: Question["kind"]) {
  const words = text.trim().split(" ");
  return words.slice(0, Math.min(kind === "complete" ? 3 : 5, Math.floor((words.length + 1) / 2)));
}

/** The answer was not known, or was told: what to go over again, as `HifzAnswer.missed` of shared/core has it. */
const missed = ({ grade, openings = 0 }: Answer) => grades.indexOf(grade) >= 2 || openings > 0;

/** As on the phones. */
const mostFaults = 20;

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
          disabled={value >= mostFaults}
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

/**
 * An examiner's sheet: how often the reader was stopped, and how often told the words. The one who listens fills it, or
 * the microphone did ([heard]) and the reader can put it right. Of an answer it heard too little of, it says so instead.
 */
function ExamMarks({
  heard,
  last,
  finish,
}: {
  heard?: Heard;
  last?: boolean;
  finish: (grade: Grade, prompts: number, openings: number) => void;
}) {
  const t = useTranslations("Hifz");
  const [prompts, setPrompts] = useState(heard?.prompts ?? 0);
  const [openings, setOpenings] = useState(heard?.openings ?? 0);
  const [counting, setCounting] = useState(heard?.grade !== "lost");
  if (!counting)
    return (
      <>
        <HeardGrade grade="lost" change={() => setCounting(true)} />
        <button
          type="button"
          className="primary-btn hifz-main w-full"
          onClick={() => finish("lost", prompts, openings)}
        >
          {t(last ? "lastQuestion" : "nextQuestion")}
        </button>
      </>
    );
  return (
    <>
      <div className="hifz-paper w-full space-y-1">
        <Counter label={t("prompts")} value={prompts} onChange={setPrompts} />
        <Counter label={t("openings")} value={openings} onChange={setOpenings} />
      </div>
      <div className="flex gap-2">
        <button
          type="button"
          className="primary-btn hifz-main flex-1"
          onClick={() => finish(prompts || openings ? "fair" : "strong", prompts, openings)}
        >
          {t(last ? "lastQuestion" : "nextQuestion")}
        </button>
        <button
          type="button"
          className="pill tonal hifz-main"
          onClick={() => finish("lost", prompts, openings)}
        >
          {t("gaveUp")}
        </button>
      </div>
    </>
  );
}

const toldClass = "flex items-center justify-center gap-2 [&>svg]:size-5";
/** The two similar ayahs of a question once it is answered, the one asked about first, with what tells them apart. */
function Told({ catalog, card }: { catalog: Catalog; card: SimilarCard }) {
  return card.places.map((place) => (
    <div key={place.key} className="hifz-paper settles">
      <p className="hifz-where">{placeName(catalog, place.key)}</p>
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
  examiner,
  last: final,
  answer,
}: {
  catalog: Catalog;
  question: Question;
  rows: Ayah[];
  table?: SimilarTable;
  lines: number;
  /** An exam, and who listens to it: it counts prompts instead of a grade. */
  examiner?: Examiner;
  /** The one after which there is only the result. */
  last?: boolean;
  answer: (answer: Answer) => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const { kind, ayah, first, last, options } = question;
  // The one who listens holds the device, and follows the answer from the start.
  const [revealed, reveal] = useState(examiner === "person");
  const [heard, setHeard] = useState<Heard>();
  /** The reader says otherwise than the microphone. */
  const [changing, setChanging] = useState(false);
  const [picked, pick] = useState<number[]>([]);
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
  const said = useMemo(
    () =>
      new AnswerWords(
        rows.slice(first, last + 1),
        opens(kind) && row ? opening(row.text, kind).length : 0,
      ),
    [rows, first, last, kind, row],
  );
  const take = useAnswer({
    question,
    words: said,
    lines,
    exam: examiner === "app",
    onHeard: (heard) => {
      setHeard(heard);
      reveal(true);
    },
  });
  if (!row || !start || !end) return null;
  const where = ({ key }: Ayah) => placeName(catalog, key);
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
  const finish = (grade: Grade) => answer({ question, grade, ayahs: heard?.ayahs });
  // A take is of one surah, and of whole ayahs.
  const recited = !choosing && !cue && !same && start.surah === end.surah;
  /** A button that offers one [value] of several: a press is the answer, and shows which was the [correct] one. */
  const option = (value: number, correct: number) => ({
    disabled: revealed,
    "aria-pressed": picked[0] === value,
    "data-right":
      revealed && (value === correct || picked[0] === value)
        ? String(value === correct)
        : undefined,
    onClick: () => {
      pick([value]);
      reveal(true);
    },
  });

  const title =
    examiner === "person"
      ? t("ask.examiner", { lines: t("lines", n(lines)) })
      : kind === "first"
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
  // The answer begins with the words of the question, and takes their place.
  else if (kind !== "order" && kind !== "first" && !(opens(kind) && revealed))
    shown = (
      <>
        {kind !== "place" && <p className="hifz-where">{where(row)}</p>}
        <p className="hifz-ayah">
          {opens(kind) ? `${opening(row.text, kind).join(" ")} …` : row.text}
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
                {...option(surah, row.surah)}
              >
                {words.surah(surah)}
              </button>
            ))}
          </div>
        )}
        {kind === "similar" && choosing && (
          <div className="space-y-2">
            {pair.map((index) => {
              const place = rows[index];
              const excerpt = card?.places.find(({ key }) => key === place?.key);
              return (
                place && (
                  <button
                    key={index}
                    type="button"
                    className="hifz-option flex-col"
                    {...option(index, first)}
                  >
                    <span className="hifz-ayah text-start">
                      {excerpt ? <Excerpt place={excerpt} plain={!revealed} /> : place.text}
                    </span>
                    {revealed && <span className="hifz-where settles">{where(place)}</span>}
                  </button>
                )
              );
            })}
          </div>
        )}
        {revealed && cue && card && <Told catalog={catalog} card={card} />}
        {heard && <HeardLegend heard={heard} words={said} />}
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
                  {heard ? (
                    <MarkedText text={item.text} from={said.start(item.key)} heard={heard} />
                  ) : (
                    item.text
                  )}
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
        {!revealed &&
          !choosing &&
          (take.running ? (
            <ListeningAnswer take={take} words={said} />
          ) : take.error || take.unheard ? (
            <UnheardAnswer take={take} />
          ) : (
            !recited && <p className="text-center text-muted-foreground">{t("reciteThen")}</p>
          ))}
      </div>
      <div className="plan-foot flex-col">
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
        ) : take.running ? (
          <ListeningFoot take={take} />
        ) : !revealed ? (
          recited ? (
            <>
              <button type="button" className="primary-btn hifz-main w-full" onClick={take.ask}>
                <Mic aria-hidden />
                {t(take.unheard || take.error ? "answer.again" : "answer.say")}
              </button>
              <button type="button" className="hifz-quiet" onClick={() => reveal(true)}>
                <Eye aria-hidden />
                {t("reveal")}
              </button>
            </>
          ) : (
            <button
              type="button"
              className="primary-btn hifz-main w-full"
              onClick={() => reveal(true)}
            >
              <Eye aria-hidden />
              {t("reveal")}
            </button>
          )
        ) : examiner ? (
          <ExamMarks
            heard={heard}
            last={final}
            finish={(grade, prompts, openings) =>
              answer({ question, grade, prompts, openings, ayahs: heard?.ayahs })
            }
          />
        ) : heard?.grade && !changing ? (
          <>
            <HeardGrade grade={heard.grade} change={() => setChanging(true)} />
            <button
              type="button"
              className="primary-btn hifz-main w-full"
              onClick={() => heard.grade && finish(heard.grade)}
            >
              {t(final ? "lastQuestion" : "nextQuestion")}
            </button>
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
      {take.phase === "intro" && <AnswerIntro take={take} />}
    </>
  );
}

/** Which question this is, drawn and in words, after the [name] of what it is about where there is one. */
function Steps({ at, total, name }: { at: number; total: number; name?: string }) {
  const t = useTranslations("Hifz");
  const label = t("questionOf", { at: formatNumber(at), total: formatNumber(total) });
  return (
    <>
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
      <p className="text-sm text-muted-foreground" aria-live="polite">
        {name && `${name} · `}
        {label}
      </p>
    </>
  );
}

/** What came of a test, just taken or an old one. */
export function Result({
  catalog,
  test,
  before,
  quiet,
  open,
  foot,
  children,
}: {
  catalog: Catalog;
  test: Test;
  /** The one before it that asked about the same thing. */
  before?: Test;
  quiet: boolean;
  open: GoTo;
  /** What to do next, above the way out. */
  foot?: ReactNode;
  children?: ReactNode;
}) {
  const { t } = useWords(catalog);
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
            {before && <p>{t("before", { score: formatNumber(before.score) })}</p>}
          </>
        )}
      </section>
      <div className="flex-1">
        {test.missed.length ? (
          <Section title={t("missed")}>
            <Rows>
              {test.missed.map((id) => {
                const key = pack(id);
                const page = pageOfAyah(key);
                return (
                  <Row
                    key={id}
                    title={placeName(catalog, key)}
                    detail={t("page", { number: formatNumber(page) })}
                    end={
                      <ArrowLeft
                        className="size-5 shrink-0 text-muted-foreground ltr:rotate-180"
                        aria-hidden
                      />
                    }
                    onClick={() => open(page, key)}
                  />
                );
              })}
            </Rows>
          </Section>
        ) : (
          <p className="text-center text-muted-foreground">{t("noneMissed")}</p>
        )}
      </div>
      {children && (
        <div className="plan-foot flex-col">
          {foot}
          {children}
        </div>
      )}
    </>
  );
}

/**
 * A test from its first question to its result, which the record keeps. «أعد ما فاتك» asks the questions missed in it
 * once more: that is practice, and the record keeps nothing of it.
 */
export function TestRun({
  catalog,
  rows,
  table,
  setup: { kind, request, marking, examiner },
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
  const [deck, setDeck] = useState(() => deckOf(hifz, request, rows, table));
  /** How often the missed ones were asked again. */
  const [round, setRound] = useState(0);
  const [answers, setAnswers] = useState<Answer[]>([]);
  const [done, setDone] = useState<{ test: Test; before?: Test }>();
  const question = deck[answers.length];
  if (done) {
    const again = answers.filter(missed).map(({ question }) => question);
    return (
      <Result
        catalog={catalog}
        test={done.test}
        before={done.before}
        quiet={hifz.record.plan.quiet}
        open={open}
        foot={
          again.length > 0 && (
            <button
              type="button"
              className="primary-btn hifz-main w-full"
              onClick={() => {
                setDeck(again);
                setRound(round + 1);
                setAnswers([]);
                setDone(undefined);
              }}
            >
              <RotateCcw aria-hidden />
              {t("retryMissed")}
            </button>
          )
        }
      >
        <button
          type="button"
          className={again.length ? "hifz-quiet" : "primary-btn hifz-main w-full"}
          onClick={close}
        >
          {t("finish")}
        </button>
      </Result>
    );
  }
  if (!question)
    return <p className="px-1 py-4">{t(rows.length === ayahCount ? "noQuestions" : "noText")}</p>;
  return (
    <>
      <Steps
        at={answers.length + 1}
        total={deck.length}
        name={round ? t("retryMissed") : undefined}
      />
      <Ask
        key={`${round}-${answers.length}`}
        catalog={catalog}
        question={question}
        rows={rows}
        table={table}
        lines={request.lines ?? 3}
        examiner={round ? undefined : examiner}
        last={answers.length + 1 === deck.length}
        answer={(answer) => {
          const next = [...answers, answer];
          setAnswers(next);
          if (next.length < deck.length) return;
          const test = scoreTest(kind, request, next, round ? undefined : marking);
          if (round) return setDone({ test });
          setDone({ test, before: hifz.testBefore(test) });
          keepTest(test, ...testPairs(test.at, next));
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
        <div className="plan-foot flex-col">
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
    return <p className="px-1 py-4">{t(rows.length === ayahCount ? "noQuestions" : "noText")}</p>;
  // The second round shows as steps of its own only once it is needed.
  const round = answers.length < 5 ? Math.min(5, deck.length) : deck.length;
  return (
    <>
      <Steps at={answers.length + 1} total={round} name={name} />
      <Ask
        key={`${juz}-${answers.length}`}
        catalog={catalog}
        question={question}
        rows={rows}
        lines={3}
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
