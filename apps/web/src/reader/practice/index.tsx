import {
  ChevronLeft,
  ChevronRight,
  Ellipsis,
  Eye,
  EyeOff,
  LayoutGrid,
  Mic,
  Minus,
  Plus,
  X,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useEffectEvent, useLayoutEffect, useRef, useState } from "react";
import { IndexIcon } from "@/components/index-icon";
import { formatNumber } from "@/lib/format";
import type { Grade, Recitation as Recorded } from "../hifz/model";
import { advanced, type Portion } from "../hifz/portion";
import { answerTo, PortionBar, PortionDone, PortionPanel } from "../hifz/session";
import { useQuiet, useSendHifz } from "../hifz/store";
import { faultsIn } from "../hifz/take";
import { useTwins } from "../hifz/twins";
import { useLinesAhead } from "../lines";
import { Mushaf } from "../mushaf";
import { Retry, revealIn, useLineImages } from "../pages";
import type { Catalog, GoTo, ReaderPage, Word } from "../types";
import { besideQuery, useMedia } from "../window-shape";
import { canVibrate } from "./chime";
import { ayahWords, step, visibility } from "./exercise";
import { type Choice, useGestures } from "./gestures";
import { Listen } from "./listen";
import { MarkPopover, Marks } from "./marks";
import { Recitation, type Warnings } from "./recitation";
import { usePracticeSettings } from "./settings";
import { SimilarSheet } from "./similar";
import { Tools } from "./tools";

interface Props {
  page: ReaderPage;
  catalog: Catalog;
  goTo: GoTo;
  /** The page on its way, or [page]. */
  at: number;
  /** Turns a page on or back, from [at]. */
  onTurn: (by: 1 | -1) => void;
  onExit: () => void;
  onIndex: () => void;
  onSettings: () => void;
  onHifz: () => void;
  /** «اختبارات» of «حفظي». */
  onTests: () => void;
  /** Whether the controls over the page show; they are the reader's bars in this mode, so a turned page keeps them. */
  controls: boolean;
  onControls: (show: boolean) => void;
  /** A take began or ended: the reader's keys must not turn the page or leave the mode under it. */
  onTake: (running: boolean) => void;
  /** The reader was just looking at this page: its words take their leave instead of being gone. */
  entering: boolean;
  /** This page was opened from the map of «حفظي», to be recited whole. */
  testing: boolean;
  /** Says that [testing] was seen to. */
  onTested: () => void;
  /** Today's portion, while the reader is in it: the page then has its bar and its grades in place of the tools. */
  portion?: Portion;
  onPortion: (portion: Portion) => void;
  onPortionEnd: () => void;
}

/** Longer than this for a page and the reader was doing something else too. */
const PAGE_MS = 300_000;
/** A take was begun on this visit: the next one of the portion does not explain itself again. */
let taken = false;

/** The words of the step [portion] is at, when it is on [page]. */
function wordsOf(portion: Portion | undefined, page: ReaderPage): Word[] | undefined {
  const item = portion?.steps[portion.index];
  return item?.page === page.page
    ? page.words.filter((w) => w.surah === item.surah && w.ayah >= item.from && w.ayah <= item.to)
    : undefined;
}

/**
 * ＋ shows the next ayah or word and − hides the last one; held, they show or hide the whole page. ＋ is a tinted pill
 * that names its step and takes the room the bar has left, − a round button beside it. With [turn] ＋ goes to the next
 * page instead; it stays the same button, or the keyboard would lose its place when it changes.
 */
function StepButton({
  show,
  byWord,
  change,
  turn,
}: {
  show: boolean;
  byWord: boolean;
  change: (show: boolean, all: boolean) => void;
  turn?: () => void;
}) {
  const t = useTranslations("Practice");
  const timer = useRef<number>(0);
  const held = useRef(false);
  const stop = () => clearTimeout(timer.current);
  useEffect(() => () => clearTimeout(timer.current), []);
  return (
    <button
      type="button"
      className={
        show
          ? "pill tonal min-w-0 flex-1 touch-manipulation select-none"
          : "icon-btn touch-manipulation bg-secondary select-none"
      }
      aria-label={t(
        turn ? "next" : show ? (byWord ? "showWord" : "show") : byWord ? "hideWord" : "hide",
      )}
      onPointerDown={(e) => {
        held.current = false;
        if (turn || !e.isPrimary || e.button !== 0) return;
        timer.current = window.setTimeout(() => {
          held.current = true;
          change(show, true);
        }, 500);
      }}
      onPointerCancel={stop}
      onPointerLeave={stop}
      onPointerUp={stop}
      onContextMenu={(e) => e.preventDefault()}
      onClick={(e) => {
        if (turn) turn();
        else if (!held.current || !e.detail) change(show, false);
        held.current = false;
      }}
    >
      {turn ? (
        <>
          <span className="truncate">{t("next")}</span>
          <ChevronRight className="rtl:rotate-180" aria-hidden />
        </>
      ) : show ? (
        <>
          <Plus aria-hidden />
          <span className="truncate">{t(byWord ? "nextWord" : "nextAyah")}</span>
        </>
      ) : (
        <Minus aria-hidden />
      )}
    </button>
  );
}

/**
 * ＋ once the whole page shows and it has nothing left to show: the way to the next page. It comes a moment late, or
 * quick taps through the last words would turn the page.
 */
function useTurns(whole: boolean) {
  const [turns, setTurns] = useState(false);
  useEffect(() => {
    if (!whole) return;
    const timer = setTimeout(() => setTurns(true), 600);
    return () => {
      clearTimeout(timer);
      setTurns(false);
    };
  }, [whole]);
  return turns;
}

export function Practice(props: Props) {
  const { portion, catalog, onPortion, onPortionEnd } = props;
  return portion?.finished ? (
    <PortionDone catalog={catalog} portion={portion} onPortion={onPortion} onExit={onPortionEnd} />
  ) : (
    <Page {...props} />
  );
}

/**
 * As on the phones (native `reader/PracticeOverPage.kt`), the page is as large as in reading. What recalling needs
 * stays in one slim bar under it: «سمّع», ＋, − and «⋯». The rest floats over the page and leaves it its size: ✕, the
 * eye and the index at the top, «أدوات الحفظ» and the page arrows over the bar. «⋯» or a tap off the text brings it;
 * going on with the page sends it away. A take leaves nothing but its own bar.
 *
 * While today's portion is recited ([Props.portion]) the page has only that around it: hidden are the words of the
 * step, not those before and after it, and the grades stand under the page, or beside it in a wide window.
 *
 * In a landscape window the same controls stand in a panel at the left (window-shape.ts `besideQuery`), all of them and
 * always, and the page has the rest; on a phone on its side it is taller than the window, and scrolls to what ＋, a take
 * or a step of the portion comes to.
 *
 * The reader keys this component by page, and by the step of a portion. Only saved progress and preferences survive a
 * page turn. */
function Page({
  page,
  catalog,
  goTo,
  at,
  onTurn,
  onExit,
  onIndex,
  onSettings,
  onHifz,
  onTests,
  controls,
  onControls,
  onTake,
  entering,
  testing,
  onTested,
  portion,
  onPortion,
  onPortionEnd,
}: Props) {
  const t = useTranslations("Practice");
  const training = useTranslations("Training");
  const reader = useTranslations("Reader");
  const side = useMedia(besideQuery);
  const stage = useRef<HTMLDivElement>(null);
  const [tools, setTools] = useState<"tools" | "review">();
  const [listening, setListening] = useState(false);
  const hints = useRef<(key: number) => boolean>(() => false);
  const {
    byWord,
    vibration = true,
    color,
    marks,
    mark,
    track,
    hideGuides,
    hideNumbers,
  } = usePracticeSettings();
  const words = page.words;
  const send = useSendHifz();
  const quiet = useQuiet();
  const item = portion?.steps[portion.index];
  const passage = item && { surah: item.surah, fromAyah: item.from, toAyah: item.to };
  const own = wordsOf(portion, page);
  // Not graded yet, a lesson is read first.
  const [learning, setLearning] = useState(item?.part === "new" && !portion?.given[portion.index]);
  const twins = useTwins(learning ? item : undefined);
  // What stays in sight whatever is hidden: the rest of the page, for a step that is not all of it.
  const around = own ? words.filter((w) => !own.includes(w)).map((w) => w.key) : [];
  const start = learning && own ? words.map((w) => w.key) : around;
  const [leaveWords] = useState(entering && !learning);
  const [shown, setShown] = useState(() => new Set(leaveWords ? words.map((w) => w.key) : start));
  /** The words of the step looked at before it was graded. */
  const helped = useRef(new Set<number>());
  // How long the step takes, unless the reader left it meanwhile.
  const began = useRef<number | undefined>(undefined);
  useEffect(() => {
    if (!learning) began.current = performance.now();
    const left = () => {
      if (document.hidden) began.current = undefined;
    };
    document.addEventListener("visibilitychange", left);
    return () => document.removeEventListener("visibilitychange", left);
  }, [learning]);
  const answered = useRef<Recorded>(undefined);
  // The words have to be painted once before they can fade.
  const leave = useEffectEvent(() => setShown(new Set(start)));
  useEffect(() => {
    if (!leaveWords) return;
    const frame = requestAnimationFrame(() => leave());
    return () => cancelAnimationFrame(frame);
  }, [leaveWords]);
  const [peeks, setPeeks] = useState(new Set<number>());
  const timers = useRef(new Map<number, number>());
  const [choice, setChoice] = useState<Choice>();
  const [comparison, setComparison] = useState<number>();
  const [listing, setListing] = useState(false);
  const [take, setTake] = useState<"passage" | "page" | undefined>(testing ? "page" : undefined);
  const reciting = take !== undefined;
  useEffect(() => {
    if (reciting) taken = true;
  }, [reciting]);
  const [current, setCurrent] = useState<number>();
  const [warnings, setWarnings] = useState<Warnings>(new Map());

  useEffect(() => {
    onTake(reciting);
    return () => onTake(false);
  }, [reciting, onTake]);
  // Once: the reader who comes back to this page later is not asked to recite it again.
  const tested = useEffectEvent(onTested);
  useEffect(() => {
    tested();
  }, []);
  useEffect(() => {
    const active = timers.current;
    return () => {
      for (const id of active.values()) clearTimeout(id);
    };
  }, []);

  function peek(key: number) {
    onControls(false);
    if (!shown.has(key) && !peeks.has(key)) {
      if (reciting && !hints.current(key)) return;
      track("peek", key);
      if (!whole) helped.current.add(key);
    }
    clearTimeout(timers.current.get(key));
    setPeeks((prior) => visibility(prior, [key], true));
    timers.current.set(
      key,
      window.setTimeout(() => {
        setPeeks((prior) => visibility(prior, [key], false));
        timers.current.delete(key);
      }, 2000),
    );
  }
  /** Records how the step went, and goes on to the next one that has no grade yet. */
  function grade(grade: Grade) {
    if (!portion || !item || !own) return;
    const before = portion.given[portion.index];
    const lines = new Set(own.map(({ line }) => line)).size;
    const time = began.current === undefined ? undefined : performance.now() - began.current;
    const timed =
      time !== undefined && !before && item.part !== "new" && time < (PAGE_MS * lines) / 15;
    const recitation: Recorded = {
      unit: item.unit,
      from: item.from,
      to: item.to,
      at: before?.at ?? Date.now(),
      grade,
      ...(grade === "strong" ? { faults: 0, ayahs: [] } : faultsIn({ words: own }, helped.current)),
    };
    const seconds = timed ? Math.round(time / 1000) : undefined;
    send({ type: "recite", recitations: [recitation], seconds });
    if (vibration && canVibrate()) navigator.vibrate(12);
    onPortion(advanced(portion, recitation));
  }
  function learned() {
    setLearning(false);
    setShown(new Set(around));
  }
  function recite(what: "passage" | "page") {
    setPeeks(new Set());
    onControls(false);
    setTake(what);
  }
  function change(show: boolean, all = false) {
    onControls(false);
    setPeeks(new Set());
    if (!all) {
      const next = step(words, shown, show, byWord);
      bring(words.filter(({ key }) => shown.has(key) !== next.has(key)).map(({ key }) => key));
    }
    setShown((prior) =>
      all ? new Set(show ? words.map((w) => w.key) : []) : step(words, prior, show, byWord),
    );
  }
  /** Scrolls a page taller than the window until [keys] are in sight. */
  function bring(keys: number[], glide = true) {
    const el = stage.current;
    if (!el || el.scrollHeight <= el.clientHeight) return;
    const boxes = [...el.querySelectorAll<HTMLElement>("[data-word]")]
      .filter((word) => keys.includes(Number(word.dataset.word)))
      .map((word) => word.getBoundingClientRect());
    if (!boxes.length) return;
    const from = el.getBoundingClientRect().top;
    const top = Math.min(...boxes.map((box) => box.top)) - from;
    const bottom = Math.max(...boxes.map((box) => box.bottom)) - from;
    if (top >= 0 && bottom <= el.clientHeight) return;
    const at = { top: top + el.scrollTop, bottom: bottom + el.scrollTop };
    const still = !glide || matchMedia("(prefers-reduced-motion: reduce)").matches;
    el.scrollTo({
      top: revealIn(el.clientHeight, el.scrollHeight, at, 0),
      behavior: still ? "instant" : "smooth",
    });
  }
  /** The eye is one of the controls over the page: they stay for its second tap. */
  function toggleWhole() {
    setPeeks(new Set());
    setShown(new Set(whole ? around : words.map((w) => w.key)));
  }
  /** What the tools lead to: their sheet closes first. */
  const fromTools = (then: () => void) => () => {
    setTools(undefined);
    then();
  };
  const gestures = useGestures({
    peek,
    choose: setChoice,
    compare: setComparison,
    toggleMark: (key) => mark(key, page.page, marks[key] ? undefined : color),
    away: () => onControls(!controls),
    toggleAyah: (ayah) => {
      onControls(false);
      const keys = ayahWords(words, ayah);
      if (keys.some((key) => !shown.has(key))) track("repeat", ayah * 1000);
      setShown((prior) =>
        visibility(
          prior,
          keys,
          keys.some((k) => !prior.has(k)),
        ),
      );
      setPeeks((prior) => visibility(prior, keys, false));
    },
    reveal: (keys) => {
      onControls(false);
      setShown((prior) => visibility(prior, keys, true));
    },
  });

  // The words are drawn from the line images, which a page drawn with its font has not decoded yet.
  const images = useLineImages(page);
  // The next page is there when it is asked for. «استمع وردّد» turns its own.
  const upcoming = portion ? portion.steps[portion.index + 1]?.page : page.page + 1;
  useLinesAhead(images.ready && !listening ? upcoming : undefined);
  // The eye hides a page that shows every word and shows any other whole, as the hold of ＋ and − does.
  const whole = words.length > 0 && words.every((w) => shown.has(w.key));
  const last = page.page >= 604;
  const turns = useTurns(whole && !last);
  const floating = (controls || side) && !reciting;
  // The voice goes on down the page, and a step of the portion may begin low on it: again when the phone is turned.
  const follow = useEffectEvent((glide: boolean) => {
    const at = current ?? own?.[0]?.key;
    if (at) bring([at], glide);
  });
  // biome-ignore lint/correctness/useExhaustiveDependencies: each word the voice comes to moves the page.
  useEffect(() => follow(true), [current]);
  // biome-ignore lint/correctness/useExhaustiveDependencies: once the page is drawn, and as the window turns.
  useLayoutEffect(() => follow(false), [images.ready, side]);
  // The step to grade again: the last one graded before this one.
  const earlier = portion
    ? Object.keys(portion.given)
        .map(Number)
        .filter((i) => i < portion.index)
        .at(-1)
    : undefined;
  const toolsDoor = (
    <button
      key="tools"
      type="button"
      className="practice-tools pill tonal"
      onClick={() => setTools("tools")}
    >
      <LayoutGrid aria-hidden />
      {training("tools")}
    </button>
  );
  const turning = (
    <div key="turning" className="practice-turning">
      <button
        type="button"
        className="icon-btn"
        aria-label={t("previous")}
        disabled={at <= 1}
        onClick={() => onTurn(-1)}
      >
        <ChevronLeft className="rtl:rotate-180" aria-hidden />
      </button>
      {/* The row covers the number the page prints. */}
      <span className="text-sm font-medium">
        {reader("page", { page: formatNumber(page.page) })}
      </span>
      <button
        type="button"
        className="icon-btn"
        aria-label={t("next")}
        disabled={at >= 604}
        onClick={() => onTurn(1)}
      >
        <ChevronRight className="rtl:rotate-180" aria-hidden />
      </button>
    </div>
  );
  const row = !portion && (
    <div key="row" className="practice-row practice-bar" inert={!floating}>
      {side ? [turning, toolsDoor] : [toolsDoor, turning]}
    </div>
  );
  const bar = (
    <div key="bar" className={portion && !reciting ? "contents" : "practice-bar"}>
      {reciting ? (
        <Recitation
          catalog={catalog}
          words={own ?? words}
          pages={[page]}
          whole={take === "page"}
          passage={passage}
          auto={portion && taken}
          onRecorded={(given) => {
            answered.current = portion && answerTo(portion, given);
          }}
          onHints={(capture) => {
            hints.current = capture;
          }}
          onClose={() => {
            if (portion && answered.current) {
              onPortion(advanced(portion, answered.current));
              return;
            }
            setTake(undefined);
            setCurrent(undefined);
            setWarnings(new Map());
          }}
          onShow={(keys, show) => setShown((prior) => visibility(prior, keys, show))}
          onTint={setCurrent}
          onWarnings={setWarnings}
        />
      ) : portion ? (
        <PortionPanel
          catalog={catalog}
          portion={portion}
          learning={learning}
          whole={whole}
          ready={!!own && images.ready}
          similar={twins?.others ?? []}
          onSimilar={() => setComparison(twins?.ayah)}
          onLearned={learned}
          onListen={() => setListening(true)}
          onRecite={() => recite("passage")}
          onShow={toggleWhole}
          onGrade={grade}
          onBack={
            earlier === undefined ? undefined : () => onPortion({ ...portion, index: earlier })
          }
        />
      ) : (
        <>
          <button
            type="button"
            className="practice-main primary-btn"
            disabled={!words.length}
            onClick={() => recite("passage")}
          >
            <Mic aria-hidden />
            <span className="recite-label">{t("reciteShort")}</span>
          </button>
          <StepButton
            show
            byWord={byWord}
            change={change}
            turn={turns ? () => onTurn(1) : undefined}
          />
          <StepButton show={false} byWord={byWord} change={change} />
          {!side && (
            <button
              type="button"
              className={controls ? "icon-btn tonal" : "icon-btn plain"}
              aria-label={t("more")}
              aria-expanded={controls}
              onClick={() => onControls(!controls)}
            >
              <Ellipsis aria-hidden />
            </button>
          )}
        </>
      )}
    </div>
  );
  return (
    <div
      className={portion ? "practice hifz-session" : side ? "practice" : "contents"}
      data-side={side ? "" : undefined}
    >
      {portion && (
        <PortionBar catalog={catalog} portion={portion} quiet={quiet} onExit={onPortionEnd} />
      )}
      {/* The mode's only top bar: the reader hides its own in practice (reader.tsx), and its heading stays for
          screen readers alone. The page prints its surah and its number itself. */}
      {!portion && (
        <div className="reader-top justify-center" inert={!floating}>
          <div className="flex w-full max-w-lg items-center gap-1">
            <button type="button" className="icon-btn" aria-label={t("exit")} onClick={onExit}>
              <X aria-hidden />
            </button>
            {/* As wide as the second button at the other end, so the name stands in the middle of the bar. */}
            {!side && <span className="icon-btn invisible" aria-hidden />}
            <p className="min-w-0 flex-1 truncate text-center font-medium">{reader("practice")}</p>
            <button
              type="button"
              className={whole ? "icon-btn tonal" : "icon-btn"}
              aria-label={t("showPage")}
              aria-pressed={whole}
              disabled={!words.length}
              onClick={toggleWhole}
            >
              {/* As in the apps: one name, pressed while the whole page shows, and the icon says the state (an open eye
                while every word shows), not the action. */}
              {whole ? <Eye aria-hidden /> : <EyeOff aria-hidden />}
            </button>
            <button type="button" className="icon-btn" aria-label={t("index")} onClick={onIndex}>
              <IndexIcon aria-hidden />
            </button>
          </div>
        </div>
      )}
      <div
        ref={stage}
        className="practice-stage grid min-h-0 flex-1 touch-none place-items-center pt-[env(safe-area-inset-top)] select-none"
        data-entering={leaveWords ? "" : undefined}
        {...(reciting
          ? {
              onClickCapture: (event) => {
                if (event.target instanceof Element) {
                  const key = Number(
                    event.target.closest<HTMLElement>("[data-word]")?.dataset.word,
                  );
                  if (key) peek(key);
                }
              },
            }
          : // The gestures capture the pointer: «إعادة المحاولة» in their place would never get its click.
            images.ready && gestures)}
      >
        {images.failed ? (
          <Retry retry={images.retry} />
        ) : images.ready ? (
          <Mushaf
            page={page}
            catalog={catalog}
            hideGuides={hideGuides}
            hideNumbers={hideNumbers}
            practice={({ key }) => {
              const hint =
                (!shown.has(key) && (peeks.has(key) || key === choice?.key)) || key === current;
              const mark = marks[key]?.color;
              return {
                hidden: !shown.has(key) && !hint,
                tint: hint ? "var(--quran-tint)" : undefined,
                mistake: warnings.get(key),
                highlight:
                  mark === "gray"
                    ? "color-mix(in srgb,var(--muted-foreground) 24%,transparent)"
                    : mark
                      ? `var(--highlight-${mark})`
                      : undefined,
              };
            }}
          />
        ) : null}
      </div>
      <div className="practice-foot flex shrink-0 justify-center px-3 pt-1 pb-[max(0.75rem,env(safe-area-inset-bottom))]">
        <div className="relative w-full max-w-lg">
          {/* Over the bar, or under it in the panel. By their keys, so that a take goes on when the phone is turned. */}
          {side ? [bar, row] : [row, bar]}
        </div>
      </div>
      {choice && (
        <MarkPopover choice={choice} onClose={() => setChoice(undefined)} page={page.page} />
      )}
      {comparison !== undefined && (
        <SimilarSheet
          catalog={catalog}
          page={page}
          start={comparison}
          alone={learning}
          onClose={() => setComparison(undefined)}
        />
      )}
      {tools && (
        <Tools
          catalog={catalog}
          start={tools}
          onClose={() => setTools(undefined)}
          onListen={fromTools(() => setListening(true))}
          onMarks={fromTools(() => setListing(true))}
          onSimilar={fromTools(() => setComparison(0))}
          onSettings={fromTools(onSettings)}
          onExit={onExit}
          onHifz={fromTools(onHifz)}
          onTests={fromTools(onTests)}
        />
      )}
      {listening && (
        <Listen
          catalog={catalog}
          page={page}
          passage={passage}
          onRecite={
            portion &&
            (() => {
              setListening(false);
              learned();
              recite("passage");
            })
          }
          onClose={() => setListening(false)}
        />
      )}
      {listing && (
        <Marks
          review={() => {
            setListing(false);
            setTools("review");
          }}
          catalog={catalog}
          goTo={goTo}
          onClose={() => setListing(false)}
        />
      )}
    </div>
  );
}
