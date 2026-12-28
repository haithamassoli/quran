import { Check, Eye, Lightbulb, MapPin, Mic, X } from "lucide-react";
import { type ReactNode, useMemo, useState } from "react";
import { formatNumber } from "@/lib/format";
import { alsoBegins, hifzHintedGrade, hifzLines, readsLike, repeatsOf } from "@/lib/quran";
import { Excerpt, placeName, Rules, Source } from "../similar/card";
import type { SimilarCard, SimilarTable } from "../similar/table";
import type { Ayah, Catalog } from "../types";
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
import { ExamMarks } from "./marks";
import type { Answer, Examiner, Grade, Heard, Question, QuestionKind } from "./model";
import { GradeChoice, StrengthIcon } from "./parts";
import { useWords } from "./words";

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

/** Where the ayah is can be asked without telling the answer. */
const placed: QuestionKind[] = ["continue", "complete", "previous", "join"];
/** The answer is words to recall, which can be given one by one. */
const worded: QuestionKind[] = [...placed, "surahs", "first"];

/** The most bars that stand for an answer: beyond them it is long, and that is all there is to see. */
const MOST_BARS = 5;
/** A bar for each of the [lines] still hidden: the reader sees how much is asked. */
function Bars({ lines }: { lines: number }) {
  const bars = Math.min(MOST_BARS, Math.ceil(lines));
  return (
    <div className="hifz-bars" aria-hidden>
      {Array.from({ length: bars }, (_, i) => {
        const part = i === bars - 1 ? Math.min(1, Math.max(0.3, lines - i)) : 1;
        // biome-ignore lint/suspicious/noArrayIndexKey: the bars are their places, and never move
        return <i key={i} style={{ width: `${part * 100}%` }} />;
      })}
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
export function Ask({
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
  /** The reader asked where the ayah is. */
  const [located, locate] = useState(false);
  /** Words of the answer the reader asked for. */
  const [hints, setHints] = useState(0);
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
  // Another ayah begins with the words on the screen. The reader cannot know which is meant, so its place is told from
  // the start and is no help.
  const common = useMemo(
    () =>
      placed.includes(kind) &&
      !!row &&
      alsoBegins(
        ayah,
        opens(kind) ? opening(row.text, kind).join(" ") : row.text,
        rows.map(({ text }) => text),
      ),
    [kind, rows, ayah, row],
  );
  /** The lines of the mushaf the whole answer fills. */
  const all = useMemo(() => hifzLines(JSON.stringify(question)), [question]);
  // A word that was told is not recalled, whatever became of the rest.
  const capped = (grade: Grade) => hifzHintedGrade(grade, hints) as Grade;
  const take = useAnswer({
    question,
    words: said,
    lines,
    exam: examiner === "app",
    onHeard: (heard) => {
      setHeard({ ...heard, grade: heard.grade && capped(heard.grade) });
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
  // The words of the question and those told go on into each other where the answer begins with the question.
  const told = Array.from({ length: hints }, (_, i) => said.text(said.given + i));
  const left = said.keys.length - said.given - hints;
  const hiding = !revealed && !choosing && !same;
  // The last ayah of a passage can go on after the lines asked for.
  const asked = kind === "continue" ? Math.min(all, lines) : all;
  const hidden = hiding && (
    <>
      {told.length > 0 && !opens(kind) && <p className="hifz-ayah">{told.join(" ")} …</p>}
      <Bars lines={(asked * left) / said.keys.length} />
    </>
  );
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
  else if (opens(kind))
    // The answer begins with the words of the question, and takes their place.
    shown = !revealed && (
      <p className="hifz-ayah hifz-opening">{[...opening(row.text, kind), ...told].join(" ")} …</p>
    );
  else if (kind !== "order" && kind !== "first")
    shown = (
      <>
        {revealed && kind !== "place" && <p className="hifz-where">{where(row)}</p>}
        {same && !revealed && <p className="hifz-where">{where(row)}</p>}
        <p className="hifz-ayah">{row.text}</p>
      </>
    );
  const locates = !revealed && placed.includes(kind);
  const hinting = !revealed && !examiner && worded.includes(kind);

  return (
    <div className="hifz-question">
      <h3 className="text-2xl leading-snug font-bold">{title}</h3>
      <div className="hifz-question-main">
        {(shown || hidden) && (
          <div
            className="hifz-paper hifz-asked"
            data-hiding={hiding && !take.running ? "" : undefined}
          >
            {locates && (
              <p role="status" className="hifz-where empty:hidden">
                {(located || common) &&
                  t("whereAyah", { surah: words.surah(row.surah), ayah: formatNumber(row.ayah) })}
              </p>
            )}
            {/* What comes before the ayah is hidden before it. */}
            {kind === "previous" && hidden}
            {shown}
            {kind !== "previous" && hidden}
            {hinting && (
              <p role="status" className="text-sm text-muted-foreground empty:hidden">
                {hints > 0 && (
                  <>
                    {/* The word is up in the ayah, and the button that told it keeps the focus. */}
                    <span className="sr-only">{told.at(-1)}. </span>
                    {t("wordCounts")}
                  </>
                )}
              </p>
            )}
            {((locates && !common) || hinting) && !take.running && (
              <div className="hifz-tools">
                {locates && !common && (
                  <button
                    type="button"
                    className="hifz-quiet"
                    aria-pressed={located}
                    onClick={() => locate(!located)}
                  >
                    <MapPin aria-hidden />
                    {t("whereIs")}
                  </button>
                )}
                {hinting && (
                  <button
                    type="button"
                    className="hifz-quiet ms-auto"
                    aria-label={t("nextWord")}
                    disabled={!left}
                    onClick={() => setHints(hints + 1)}
                  >
                    <Lightbulb aria-hidden />
                    {t("word")}
                  </button>
                )}
              </div>
            )}
          </div>
        )}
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
      </div>
      <div className="hifz-question-side">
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
        {heard && <HeardLegend heard={heard} words={said} />}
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
                <button
                  type="button"
                  className="pill tonal hifz-main w-full"
                  onClick={() => reveal(true)}
                >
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
              best={capped("strong")}
              onChange={finish}
            />
          )}
        </div>
      </div>
      {take.phase === "intro" && <AnswerIntro take={take} />}
    </div>
  );
}
