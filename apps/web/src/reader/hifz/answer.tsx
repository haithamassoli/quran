/**
 * An answer recited to the microphone, in the question itself: what listens (`useAnswer`), and what the reader sees
 * while it does and after. What is made of it is in answer-take.ts.
 */
import { Mic, Square } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { createChime } from "../practice/chime";
import { type Failure, type Sdk, startTake } from "../practice/reciter";
import { usePracticeSettings } from "../practice/settings";
import { Sheet } from "../sheet";
import { AnswerTake, type AnswerWords } from "./answer-take";
import type { Grade, Heard, Question } from "./model";
import { StrengthIcon } from "./parts";

type Phase = "idle" | "intro" | "preparing" | "listening" | "finishing";
/** What of a running take is on the screen. */
type Shown = Pick<AnswerTake, "recognized" | "stopped" | "told">;
const nothing: Shown = { recognized: false, stopped: undefined, told: undefined };

/** The reader has read what listening does, on this visit. */
let introduced = false;
/** Kept between questions: loaded already, a take starts within the tap, which Safari asks of whatever makes sound. */
let loaded: Sdk | undefined;

export function useAnswer({
  question,
  words,
  lines,
  exam,
  onHeard,
}: {
  question: Question;
  words: AnswerWords;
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
    const show = () => {
      const { recognized, stopped, told } = answer;
      setShown((was) =>
        was.recognized === recognized && was.stopped === stopped && was.told === told
          ? was
          : { recognized, stopped, told },
      );
    };
    take.current = startTake(
      sdk,
      { passage: words.passage },
      {
        progress: setProgress,
        listening: () => setPhase("listening"),
        event: (event) => {
          answer.receive(event);
          show();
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
    /** «انتهيت»: the last decisions still come. */
    finish: () => {
      log.current?.finish();
      setPhase("finishing");
      void take.current?.stop();
    },
    /** «افتح عليّ». */
    tell: () => {
      const answer = log.current;
      if (!answer || phase !== "listening") return;
      answer.tell();
      setShown({
        recognized: answer.recognized,
        stopped: answer.stopped,
        told: answer.told,
      });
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

/** While the microphone listens: one large sign that it does, what it is doing, and in an exam where it stopped. */
export function ListeningAnswer({ take, words }: { take: Listening; words: AnswerWords }) {
  const t = useTranslations("Hifz");
  const practice = useTranslations("Practice");
  const { phase, progress, recognized, stopped, told, tell } = take;
  return (
    <>
      <div className="flex flex-col items-center gap-4 py-6 text-center">
        <span
          aria-hidden
          className="take-tile hifz-listening"
          data-listening={phase === "listening" ? "" : undefined}
        >
          <i />
          <i />
          <i />
          <i />
          <i />
        </span>
        <p role="status" className="text-xl font-semibold">
          {phase === "listening"
            ? t(recognized ? "answer.follows" : "answer.listens")
            : phase === "finishing"
              ? practice("finishing")
              : progress > 0 && progress < 100
                ? practice("loading", { percent: formatNumber(progress) })
                : practice("preparing")}
        </p>
      </div>
      {stopped !== undefined ? (
        <div role="alert" className="hifz-heard" data-strength="weak">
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
          <div role="status" className="hifz-paper settles text-center">
            <p className="hifz-where">{t("answer.told")}</p>
            <p className="hifz-ayah">{words.text(told)}</p>
          </div>
        )
      )}
    </>
  );
}

export function ListeningFoot({ take: { phase, finish, cancel } }: { take: Listening }) {
  const t = useTranslations("Hifz");
  const practice = useTranslations("Practice");
  return (
    <>
      <button
        type="button"
        className="primary-btn hifz-main w-full"
        disabled={phase !== "listening"}
        onClick={finish}
      >
        <Square aria-hidden />
        {t("answer.done")}
      </button>
      <button type="button" className="hifz-quiet" onClick={cancel}>
        {practice("cancel")}
      </button>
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

/** The text of one ayah of an answer; [from] is the place of its first word in the whole of it. */
export function MarkedText({ text, from, heard }: { text: string; from: number; heard: Heard }) {
  return text.split(" ").map((word, at) => {
    const place = from + at;
    return (
      // biome-ignore lint/suspicious/noArrayIndexKey: the words of an ayah are their places, and never move
      <span key={at}>
        {at > 0 && " "}
        {heard.faults.includes(place) ? (
          <mark className="hifz-fault">{word}</mark>
        ) : heard.unheard.includes(place) ? (
          <span className="hifz-unheard">{word}</span>
        ) : (
          word
        )}
      </span>
    );
  });
}
