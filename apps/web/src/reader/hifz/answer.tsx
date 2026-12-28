/**
 * An answer recited to the microphone, in the question itself: what listens (`useAnswer`), and what the reader sees
 * while it does and after. What is made of it is in answer-take.ts.
 */
import { ArrowDown, Mic, Square } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { createChime } from "../practice/chime";
import { type Failure, type Sdk, startTake } from "../practice/reciter";
import { usePracticeSettings } from "../practice/settings";
import { Sheet } from "../sheet";
import { AnswerTake, type AnswerWords } from "./answer-take";
import type { Follow } from "./answer-text";
import type { Grade, Heard, Question } from "./model";
import { StrengthIcon } from "./parts";

type Phase = "idle" | "intro" | "preparing" | "listening" | "finishing";
/** What of a running take is on the screen. */
type Shown = Pick<AnswerTake, "recognized" | "stopped" | "told" | "at" | "read"> & {
  /** The end of what was asked is behind the reader. */
  through: boolean;
};
const nothing: Shown = {
  recognized: false,
  stopped: undefined,
  told: undefined,
  at: undefined,
  read: [],
  through: false,
};
/** Longer than a breath between two ayahs, and short enough that nobody looks for the button. */
const END_SILENCE = 2500;

/** The reader has read what listening does, on this visit. */
let introduced = false;
/** Kept between questions: loaded already, a take starts within the tap, which Safari asks of whatever makes sound. */
let loaded: Sdk | undefined;

export function useAnswer({
  question,
  words,
  given,
  lines,
  exam,
  onHeard,
}: {
  question: Question;
  words: AnswerWords;
  /** How many of the first words are on the screen, those the reader asked for included. */
  given: number;
  lines: number;
  /** The app stops the reader at a mistake, as an examiner does. */
  exam: boolean;
  onHeard: (heard: Heard) => void;
}) {
  const { vibration = true } = usePracticeSettings();
  const [phase, setPhase] = useState<Phase>("idle");
  const [progress, setProgress] = useState(0);
  const [error, setError] = useState<Failure>();
  /** The take before ended without an answer in it. */
  const [unheard, setUnheard] = useState(false);
  const [shown, setShown] = useState(nothing);
  const [chime] = useState(createChime);
  const log = useRef<AnswerTake>(undefined);
  const take = useRef<ReturnType<typeof startTake>>(undefined);
  /** The latest attempt: one that was left before the engine came must not start with it. */
  const attempt = useRef(0);
  const running = phase === "preparing" || phase === "listening" || phase === "finishing";

  function drop() {
    attempt.current++;
    take.current?.cancel();
    take.current = undefined;
  }
  function cancel() {
    drop();
    setPhase("idle");
  }
  useEffect(
    () => () => {
      attempt.current++;
      take.current?.cancel();
      chime.close();
    },
    [chime],
  );
  // A page that is not on the screen loses the microphone, and half an answer says nothing of the reader.
  useEffect(() => {
    if (!running) return;
    const interrupt = () => {
      if (!document.hidden) return;
      attempt.current++;
      take.current?.cancel();
      setPhase("idle");
    };
    document.addEventListener("visibilitychange", interrupt);
    return () => document.removeEventListener("visibilitychange", interrupt);
  }, [running]);
  // Minutes can pass without a touch. Where the browser has no such lock the screen dims as always.
  useEffect(() => {
    if (phase !== "listening") return;
    const lock = navigator.wakeLock?.request("screen").catch(() => undefined);
    return () => void lock?.then((held) => held?.release());
  }, [phase]);

  function fail(reason: Failure) {
    setError(reason);
    setPhase("idle");
  }
  function start(sdk: Sdk) {
    const answer = new AnswerTake(words, exam, () => chime.stop(vibration));
    log.current = answer;
    take.current = startTake(
      sdk,
      { passage: words.passage },
      {
        progress: setProgress,
        listening: () => setPhase("listening"),
        event: (event) => {
          answer.receive(event);
          show(answer);
        },
        review: () => {
          const heard = answer.heard(question, lines);
          setPhase("idle");
          if (heard.grade) onHeard(heard);
          else setUnheard(true);
        },
        failed: fail,
      },
    );
  }
  function show(answer: AnswerTake) {
    const { recognized, stopped, told, at, read } = answer;
    const now = {
      recognized,
      stopped,
      told,
      at,
      read,
      through: answer.through(question, given, lines),
    };
    // The engine says the same again many times a second.
    setShown((was) => (JSON.stringify(was) === JSON.stringify(now) ? was : now));
  }
  /** «انتهيت»: the last decisions still come. */
  function finish() {
    log.current?.finish();
    setPhase("finishing");
    void take.current?.stop();
  }
  // Each word heard is another [shown], and begins the silence anew.
  const over = phase === "listening" && shown.through ? shown : undefined;
  // biome-ignore lint/correctness/useExhaustiveDependencies: `finish` has only refs and setters
  useEffect(() => {
    if (!over) return;
    const timer = setTimeout(finish, END_SILENCE);
    return () => clearTimeout(timer);
  }, [over]);
  function begin() {
    drop();
    const id = attempt.current;
    setProgress(0);
    setShown(nothing);
    setError(undefined);
    setUnheard(false);
    setPhase("preparing");
    if (exam) chime.prepare();
    if (loaded) return start(loaded);
    import("@tilawa/core/web").then(
      (sdk) => {
        loaded = sdk;
        if (attempt.current === id) start(sdk);
      },
      () => {
        if (attempt.current === id) fail("loadError");
      },
    );
  }

  return {
    phase,
    running,
    progress,
    error,
    unheard,
    ...shown,
    cancel,
    /** «سمّع الجواب», and another attempt. */
    ask: () => {
      if (introduced) return begin();
      setPhase("intro");
      // While they read. A failure is for the tap that needs it.
      void import("@tilawa/core/web").then(
        (sdk) => {
          loaded = sdk;
        },
        () => {},
      );
    },
    accept: () => {
      introduced = true;
      begin();
    },
    finish,
    /** «افتح عليّ». */
    tell: () => {
      const answer = log.current;
      if (!answer || phase !== "listening") return;
      answer.tell();
      show(answer);
    },
  };
}
export type Listening = ReturnType<typeof useAnswer>;

/** What listening does, before the first time the microphone opens. */
export function AnswerIntro({ take: { accept, cancel } }: { take: Listening }) {
  const t = useTranslations("Hifz");
  const practice = useTranslations("Practice");
  return (
    <Sheet title={t("answer.say")} onClose={cancel}>
      <div className="space-y-4 p-5">
        <p>{t("answer.intro")}</p>
        <p className="text-sm text-muted-foreground">
          {practice("privacy")}{" "}
          <a
            className="underline"
            href="https://github.com/yazinsai/tilawa/blob/v2.5.1/NOTICE.md"
            target="_blank"
            rel="noreferrer"
          >
            {practice("credits")}
          </a>
        </p>
        <button type="button" className="primary-btn hifz-main w-full" onClick={accept}>
          <Mic aria-hidden />
          {t("answer.say")}
        </button>
      </div>
    </Sheet>
  );
}

/**
 * While the microphone listens: where an exam stopped the reader, the way to end the answer, and what the microphone is
 * doing. The place of the voice is on the card; once the reader has scrolled away from it, the way back is here.
 */
export function ListeningFoot({
  take: { phase, progress, recognized, stopped, told, tell, finish, cancel },
  words,
  follow,
}: {
  take: Listening;
  words: AnswerWords;
  follow: Follow;
}) {
  const t = useTranslations("Hifz");
  const practice = useTranslations("Practice");
  return (
    <>
      {stopped !== undefined ? (
        <div role="alert" className="hifz-heard w-full" data-strength="weak">
          <div className="flex items-center gap-3">
            <p className="min-w-0 flex-1 font-semibold">
              {t(stopped ? "answer.stop" : "answer.stopFirst")}
            </p>
            <button type="button" className="hifz-quiet" onClick={tell}>
              {t("answer.tell")}
            </button>
          </div>
          {/* Where to go back to, and never what comes after it. */}
          {stopped > 0 && <p className="hifz-ayah text-center">{words.before(stopped)}</p>}
        </div>
      ) : (
        told !== undefined && (
          <div role="status" className="hifz-paper settles flex w-full items-center gap-3">
            <p className="hifz-where">{t("answer.told")}</p>
            <p className="hifz-ayah min-w-0 flex-1 text-center">{words.text(told)}</p>
          </div>
        )
      )}
      <button
        type="button"
        className="primary-btn hifz-main w-full"
        disabled={phase !== "listening"}
        onClick={finish}
      >
        <Square aria-hidden />
        {t("answer.done")}
      </button>
      <div className="hifz-foot-row">
        {follow.astray ? (
          <button type="button" className="pill tonal" onClick={follow.comeBack}>
            <ArrowDown aria-hidden />
            {t("answer.back")}
          </button>
        ) : (
          <p role="status" className="hifz-status">
            {phase === "listening" && (
              <span aria-hidden className="take-tile hifz-wave" data-listening="">
                <i />
                <i />
                <i />
                <i />
                <i />
              </span>
            )}
            {phase === "listening"
              ? t(recognized ? "answer.follows" : "answer.listens")
              : phase === "finishing"
                ? practice("finishing")
                : progress > 0 && progress < 100
                  ? practice("loading", { percent: formatNumber(progress) })
                  : practice("preparing")}
          </p>
        )}
        <button type="button" className="hifz-quiet" onClick={cancel}>
          {practice("cancel")}
        </button>
      </div>
    </>
  );
}

/** Why there is no answer yet: another attempt, and no mistake. */
export function UnheardAnswer({ take: { error } }: { take: Listening }) {
  const t = useTranslations("Hifz");
  const practice = useTranslations("Practice");
  return (
    <div role="alert" className="hifz-paper settles">
      {error ? (
        <p>{practice(error)}</p>
      ) : (
        <>
          <p className="font-semibold">{t("answer.unheard")}</p>
          <p className="text-sm text-muted-foreground">{t("answer.unheardHint")}</p>
        </>
      )}
    </div>
  );
}

/** What the microphone makes of the answer, for the reader to confirm by going on or to [change]. */
export function HeardGrade({ grade, change }: { grade: Grade; change: () => void }) {
  const t = useTranslations("Hifz");
  return (
    <div role="status" className="hifz-heard settles w-full" data-strength={grade}>
      <div className="flex items-center gap-3">
        <span className="hifz-verdict">
          <StrengthIcon strength={grade} />
        </span>
        <span className="min-w-0 flex-1">
          <span className="block text-sm">{t("answer.heard")}</span>
          <span className="block text-lg leading-snug font-bold">
            {t(grade === "lost" ? "gaveUp" : `grade.${grade}`)}
          </span>
        </span>
        <button type="button" className="hifz-quiet" onClick={change}>
          {t("answer.change")}
        </button>
      </div>
    </div>
  );
}

/** What the marks in the answer mean, where it has any. */
export function HeardLegend({ heard, words }: { heard: Heard; words: AnswerWords }) {
  const t = useTranslations("Hifz");
  const says = [
    { text: t("answer.marked"), places: heard.faults },
    { text: t("answer.unmarked"), places: heard.unheard },
  ].filter(({ places }) => places.length);
  return (
    says.length > 0 && (
      <p className="px-1 text-muted-foreground">
        {says.map(({ text, places }) => (
          <span key={text}>
            {text} {/* A screen reader does not tell how a word looks. */}
            <span className="sr-only">{places.map((place) => words.text(place)).join("، ")}. </span>
          </span>
        ))}
      </p>
    )
  );
}
