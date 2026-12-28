import { RotateCcw, Timer } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useState } from "react";
import { createPortal } from "react-dom";
import { formatNumber } from "@/lib/format";
import { ayahCount, hifzPlacement } from "@/lib/quran";
import { readData } from "../data";
import { Retry } from "../pages";
import { loadTable, type SimilarTable, tableOf } from "../similar/table";
import type { Ayah, Catalog, GoTo } from "../types";
import { useRead } from "../use-read";
import { clockText, useTimeLeft } from "./clock";
import type { Answer, Grade, Question, Request, Test } from "./model";
import { grades } from "./model";
import { testPairs } from "./pairs";
import { type Deck, postponable, postpone, returned, takeBack, waiting } from "./postpone";
import { Ask } from "./question";
import { missed, Result } from "./result";
import type { Setup } from "./setup";
import { type Hifz, juzs, pagesOfJuz, scoreTest, unitsOfPages, useKeepTest } from "./store";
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

function deckOf(
  { book }: Hifz,
  request: Request,
  rows: Ayah[],
  table?: SimilarTable,
  /** The questions so far of a test without a number of them. */
  before?: Question[],
): Question[] {
  if (rows.length !== ayahCount) return [];
  return JSON.parse(
    book.deck(
      JSON.stringify(request),
      rows.map((row) => row.text),
      table?.book,
      before ? JSON.stringify(before) : null,
    ),
  );
}

/**
 * Which question this is: in words in the [head] of the sheet, and drawn under it, or in it where the window is too low
 * for a line of its own (hifz.css). [name] is what the questions are about, where the title does not say.
 */
function Steps({
  head,
  at,
  total,
  name,
}: {
  head: Element | null;
  at: number;
  total: number;
  name?: string;
}) {
  const t = useTranslations("Hifz");
  const numbers = { at: formatNumber(at), total: formatNumber(total) };
  const label = t("questionOf", numbers);
  const bar = (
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
  return (
    <>
      {head &&
        createPortal(
          <>
            {bar}
            <span className="hifz-count" aria-live="polite">
              <span className="sr-only">{label}</span>
              <span aria-hidden>{t("position", numbers)}</span>
            </span>
          </>,
          head,
        )}
      {bar}
      {name && <p className="px-1 text-sm text-muted-foreground">{name}</p>}
    </>
  );
}

/** The head of a test that has no number of questions: what is left of its time, or how far it is, and its end. */
function OpenHead({
  head,
  at,
  left,
  end,
}: {
  head: Element | null;
  at: number;
  /** Milliseconds, for a test with a clock. */
  left?: number;
  end: () => void;
}) {
  const t = useTranslations("Hifz");
  const count = t("questionAt", { at: formatNumber(at) });
  return (
    head &&
    createPortal(
      <>
        {left === undefined ? (
          <span className="hifz-count" aria-live="polite">
            {count}
          </span>
        ) : (
          <span
            className="hifz-count"
            role="timer"
            aria-label={t("timeLeft", { time: clockText(left) })}
          >
            <Timer className="size-4" aria-hidden />
            {clockText(left)}
          </span>
        )}
        <button type="button" className="pill tonal" onClick={end}>
          {t("endTest")}
        </button>
      </>,
      head,
    )
  );
}

/** The questions of a test one after the other, until they, the time or the reader end it. */
function Questions({
  catalog,
  rows,
  table,
  setup: { request, examiner },
  hifz,
  again,
  head,
  done,
  leave,
}: {
  catalog: Catalog;
  rows: Ayah[];
  table?: SimilarTable;
  setup: Setup;
  hifz: Hifz;
  /** These once more, instead of questions of their own. */
  again?: Question[];
  head: Element | null;
  /** Of the questions put off, [left] had no answer when it ended. */
  done: (answers: Answer[], left: number) => void;
  /** Ended before there was an answer. */
  leave: () => void;
}) {
  const { t } = useWords(catalog);
  const open = !again && (request.endless || !!request.minutes);
  const [deck, setDeck] = useState<Deck>(() => ({
    questions: again ?? deckOf(hifz, request, rows, table),
    postponed: 0,
  }));
  const [answers, setAnswers] = useState<Answer[]>([]);
  const left = useTimeLeft((open && request.minutes) || 0);
  const { questions } = deck;
  const question = questions[answers.length];
  if (!question)
    return <p className="px-1 py-4">{t(rows.length === ayahCount ? "noQuestions" : "noText")}</p>;
  const at = answers.length + 1;
  // The question on the screen when the time ends is still answered: nobody is cut off in the middle of an ayah.
  const last = open ? left === 0 : at === questions.length;
  // An exam gives its questions in their order.
  const later = (again || !examiner) && left !== 0 && postponable(deck, answers.length);
  return (
    <>
      {open ? (
        <OpenHead
          head={head}
          at={at}
          left={left}
          end={() => (answers.length ? done(answers, waiting(deck, answers.length)) : leave())}
        />
      ) : (
        <Steps
          head={head}
          at={at}
          total={questions.length}
          name={again ? t("retryMissed") : undefined}
        />
      )}
      {left !== undefined && (
        <p role="status" className="hifz-heard font-semibold empty:hidden" data-strength="fair">
          {last && t("timeUp")}
        </p>
      )}
      <Ask
        key={`${at}-${deck.postponed}`}
        catalog={catalog}
        question={question}
        rows={rows}
        table={table}
        lines={request.lines ?? 3}
        examiner={again ? undefined : examiner}
        last={last}
        returned={returned(deck, answers.length)}
        postpone={later ? () => setDeck(postpone(deck, answers.length)) : undefined}
        undo={deck.fresh ? () => setDeck(takeBack(deck, answers.length)) : undefined}
        answer={(answer) => {
          const next = [...answers, answer];
          if (last) return done(next, waiting(deck, next.length));
          if (next.length < questions.length) setDeck({ ...deck, fresh: false });
          else {
            const more = deckOf(hifz, request, rows, table, questions);
            if (!more.length) return done(next, 0);
            setDeck({ questions: [...questions, ...more], postponed: 0 });
          }
          setAnswers(next);
        }}
      />
    </>
  );
}

/**
 * A test from its first question to its result, which the record keeps unless it is a trial. «أعد ما فاتك» asks the
 * questions missed in it once more: that is practice, and the record keeps nothing of it.
 */
export function TestRun({
  catalog,
  rows,
  table,
  setup,
  hifz,
  head,
  ended,
  open,
  close,
}: {
  catalog: Catalog;
  rows: Ayah[];
  table?: SimilarTable;
  setup: Setup;
  hifz: Hifz;
  /** The end of the sheet's head, where the test says how far it is. */
  head: Element | null;
  /** The result is on the screen, or questions are again. */
  ended: (over: boolean) => void;
  open: GoTo;
  close: () => void;
}) {
  const { kind, request, marking, name, trial } = setup;
  const { t } = useWords(catalog);
  const keepTest = useKeepTest();
  /** Counts the runs, each with its own questions or those missed [again]. */
  const [run, setRun] = useState<{ at: number; again?: Question[] }>({ at: 0 });
  const [done, setDone] = useState<{
    test: Test;
    answers: Answer[];
    left: number;
    before?: Test;
  }>();
  if (!done)
    return (
      <Questions
        key={run.at}
        catalog={catalog}
        rows={rows}
        table={table}
        setup={setup}
        hifz={hifz}
        again={run.again}
        head={head}
        leave={close}
        done={(answers, left) => {
          ended(true);
          const test = scoreTest(kind, request, answers, run.again ? undefined : marking, name);
          if (run.again || trial) return setDone({ test, answers, left });
          setDone({ test, answers, left, before: hifz.testBefore(test) });
          keepTest(test, ...testPairs(test.at, answers));
        }}
      />
    );
  const { test, answers, left, before } = done;
  const start = (again?: Question[]) => {
    ended(false);
    setRun({ at: run.at + 1, again });
    setDone(undefined);
  };
  const again = answers.filter(missed).map(({ question }) => question);
  // Of single ayahs there are no other questions: they are what the test is of.
  const others = !run.again && !request.pairs?.length && !request.scope?.ayahs.length;
  return (
    <Result
      catalog={catalog}
      test={test}
      asked={answers.flatMap((answer) => {
        const wrong = missed(answer) ? answer.ayahs?.[0] : undefined;
        const key = rows[wrong ?? answer.question.first]?.key;
        return key ? { key, answer } : [];
      })}
      trial={trial}
      left={left}
      before={before}
      quiet={hifz.record.plan.quiet}
      open={open}
    >
      {again.length > 0 && (
        <button type="button" className="primary-btn hifz-main w-full" onClick={() => start(again)}>
          <RotateCcw aria-hidden />
          {t("retryMissed")}
        </button>
      )}
      <div className="flex w-full gap-2">
        {others && (
          <button type="button" className="pill tonal hifz-main flex-1" onClick={() => start()}>
            {t("otherQuestions")}
          </button>
        )}
        <button
          type="button"
          className={`${again.length ? "pill tonal" : "primary-btn"} hifz-main flex-1`}
          onClick={close}
        >
          {t("finish")}
        </button>
      </div>
    </Result>
  );
}

/** «لا أدري» made sure of: a few questions about each juz, as many as it takes to tell (`hifzPlacement`). */
export function Placement({
  catalog,
  rows,
  hifz,
  head,
  close,
}: {
  catalog: Catalog;
  rows: Ayah[];
  hifz: Hifz;
  head: Element | null;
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
      <Steps head={head} at={answers.length + 1} total={round} name={name} />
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
