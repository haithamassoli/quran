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
import { useEffect, useEffectEvent, useRef, useState } from "react";
import { IndexIcon } from "@/components/index-icon";
import { formatNumber } from "@/lib/format";
import { Mushaf } from "../mushaf";
import { Retry, useLineImages } from "../pages";
import type { Catalog, GoTo, ReaderPage } from "../types";
import { ayahWords, step, visibility } from "./exercise";
import { type Choice, useGestures } from "./gestures";
import { MarkPopover, Marks } from "./marks";
import { Recitation, type Warnings } from "./recitation";
import { usePracticeSettings } from "./settings";
import { SimilarSheet } from "./similar";
import { Tools } from "./tools";

interface Props {
  page: ReaderPage;
  catalog: Catalog;
  goTo: GoTo;
  onExit: () => void;
  onIndex: () => void;
  onSettings: () => void;
  /** Whether the controls over the page show; they are the reader's bars in this mode, so a turned page keeps them. */
  controls: boolean;
  onControls: (show: boolean) => void;
  /** A take began or ended: the reader's keys must not turn the page or leave the mode under it. */
  onTake: (running: boolean) => void;
  /** The reader was just looking at this page: its words take their leave instead of being gone. */
  entering: boolean;
  /** This page was opened from the map of the pages, to be recited whole. */
  testing: boolean;
  /** Asks for [testing] on the page that opens next, or, without a page, says it was seen to. */
  onTest: (page?: number) => void;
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

/**
 * As on the phones (native `reader/PracticeOverPage.kt`), the page is as large as in reading. What recalling needs
 * stays in one slim bar under it: «سمّع», ＋, − and «⋯». The rest floats over the page and leaves it its size: ✕, the
 * eye and the index at the top, «أدوات الحفظ» and the page arrows over the bar. «⋯» or a tap off the text brings it;
 * going on with the page sends it away. A take leaves nothing but its own bar.
 *
 * The reader keys this component by page. Only saved progress and preferences survive a page turn. */
export function Practice({
  page,
  catalog,
  goTo,
  onExit,
  onIndex,
  onSettings,
  controls,
  onControls,
  onTake,
  entering,
  testing,
  onTest,
}: Props) {
  const t = useTranslations("Practice");
  const training = useTranslations("Training");
  const reader = useTranslations("Reader");
  const [tools, setTools] = useState<"tools" | "review">();
  const hints = useRef<(key: number) => boolean>(() => false);
  const { byWord, color, marks, mark, track, hideGuides, hideNumbers } = usePracticeSettings();
  const words = page.words;
  const [leaveWords] = useState(entering);
  const [shown, setShown] = useState(() => new Set(leaveWords ? words.map((w) => w.key) : []));
  // The words have to be painted once before they can fade.
  useEffect(() => {
    if (!leaveWords) return;
    const frame = requestAnimationFrame(() => setShown(new Set()));
    return () => cancelAnimationFrame(frame);
  }, [leaveWords]);
  const [peeks, setPeeks] = useState(new Set<number>());
  const timers = useRef(new Map<number, number>());
  const [choice, setChoice] = useState<Choice>();
  const [comparison, setComparison] = useState<number>();
  const [listing, setListing] = useState(false);
  const [take, setTake] = useState<"passage" | "page" | undefined>(testing ? "page" : undefined);
  const reciting = take !== undefined;
  const [current, setCurrent] = useState<number>();
  const [warnings, setWarnings] = useState<Warnings>(new Map());

  useEffect(() => {
    onTake(reciting);
    return () => onTake(false);
  }, [reciting, onTake]);
  // Once: the reader who comes back to this page later is not asked to recite it again.
  const tested = useEffectEvent(() => onTest());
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
  function recite(what: "passage" | "page") {
    setPeeks(new Set());
    onControls(false);
    setTake(what);
  }
  function change(show: boolean, all = false) {
    onControls(false);
    setPeeks(new Set());
    setShown((prior) =>
      all ? new Set(show ? words.map((w) => w.key) : []) : step(words, prior, show, byWord),
    );
  }
  /** The eye is one of the controls over the page: they stay for its second tap. */
  function toggleWhole() {
    setPeeks(new Set());
    setShown(new Set(whole ? [] : words.map((w) => w.key)));
  }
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
  // The eye hides a page that shows every word and shows any other whole, as the hold of ＋ and − does.
  const whole = words.length > 0 && words.every((w) => shown.has(w.key));
  const last = page.page >= 604;
  const turns = useTurns(whole && !last);
  const floating = controls && !reciting;
  return (
    <>
      {/* The mode's only top bar: the reader hides its own in practice (reader.tsx), and its heading stays for
          screen readers alone. The page prints its surah and its number itself. */}
      <div className="reader-top justify-center" inert={!floating}>
        <div className="flex w-full max-w-lg items-center gap-1">
          <button type="button" className="icon-btn" aria-label={t("exit")} onClick={onExit}>
            <X aria-hidden />
          </button>
          {/* As wide as the second button at the other end, so the name stands in the middle of the bar. */}
          <span className="icon-btn invisible" aria-hidden />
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
      <div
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
      <div className="flex shrink-0 justify-center px-3 pt-1 pb-[max(0.75rem,env(safe-area-inset-bottom))]">
        <div className="relative w-full max-w-lg">
          <div className="practice-row practice-bar" inert={!floating}>
            <button type="button" className="pill tonal" onClick={() => setTools("tools")}>
              <LayoutGrid aria-hidden />
              {training("tools")}
            </button>
            <button
              type="button"
              className="icon-btn ms-auto"
              aria-label={t("previous")}
              disabled={page.page <= 1}
              onClick={() => goTo(page.page - 1)}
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
              disabled={last}
              onClick={() => goTo(page.page + 1)}
            >
              <ChevronRight className="rtl:rotate-180" aria-hidden />
            </button>
          </div>
          <div className="practice-bar">
            {reciting ? (
              <Recitation
                catalog={catalog}
                words={words}
                pages={[page]}
                whole={take === "page"}
                onHints={(capture) => {
                  hints.current = capture;
                }}
                onClose={() => {
                  setTake(undefined);
                  setCurrent(undefined);
                  setWarnings(new Map());
                }}
                onShow={(keys, show) => setShown((prior) => visibility(prior, keys, show))}
                onTint={setCurrent}
                onWarnings={setWarnings}
              />
            ) : (
              <>
                <button
                  type="button"
                  className="primary-btn"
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
                  turn={turns ? () => goTo(page.page + 1) : undefined}
                />
                <StepButton show={false} byWord={byWord} change={change} />
                <button
                  type="button"
                  className={controls ? "icon-btn tonal" : "icon-btn plain"}
                  aria-label={t("more")}
                  aria-expanded={controls}
                  onClick={() => onControls(!controls)}
                >
                  <Ellipsis aria-hidden />
                </button>
              </>
            )}
          </div>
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
          onClose={() => setComparison(undefined)}
        />
      )}
      {tools && (
        <Tools
          catalog={catalog}
          page={page}
          goTo={goTo}
          start={tools}
          onClose={() => setTools(undefined)}
          onMarks={() => {
            setTools(undefined);
            setListing(true);
          }}
          onSimilar={() => {
            setTools(undefined);
            setComparison(0);
          }}
          onSettings={() => {
            setTools(undefined);
            onSettings();
          }}
          onExit={onExit}
          onTest={(n) => {
            setTools(undefined);
            if (n === page.page) recite("page");
            else {
              onTest(n);
              goTo(n);
            }
          }}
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
    </>
  );
}
