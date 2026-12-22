import {
  ChevronLeft,
  ChevronRight,
  Eye,
  EyeOff,
  LayoutGrid,
  Mic,
  Minus,
  Plus,
  X,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { IndexIcon } from "@/components/index-icon";
import { formatNumber } from "@/lib/format";
import { Mushaf } from "../mushaf";
import { Retry, useLineImages } from "../pages";
import type { Catalog, GoTo, ReaderPage } from "../types";
import { ayahWords, step, visibility } from "./exercise";
import { type Choice, useGestures } from "./gestures";
import { MarkPopover, Marks } from "./marks";
import { Recitation } from "./recitation";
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
  /** The reader was just looking at this page: its words take their leave instead of being gone. */
  entering: boolean;
}

/**
 * ＋ shows the next ayah or word and − hides the last one; held, they show or hide the whole page. ＋ is a tinted pill
 * that names its step, − a small round button beside it: 40 px drawn in a 44 px target.
 */
function StepButton({
  show,
  byWord,
  change,
}: {
  show: boolean;
  byWord: boolean;
  change: (show: boolean, all: boolean) => void;
}) {
  const t = useTranslations("Practice");
  const timer = useRef<number>(0);
  const held = useRef(false);
  const stop = () => clearTimeout(timer.current);
  useEffect(() => () => clearTimeout(timer.current), []);
  return (
    <button
      type="button"
      className="group grid h-11 min-w-11 shrink-0 touch-manipulation place-items-center rounded-full select-none"
      aria-label={t(show ? (byWord ? "showWord" : "show") : byWord ? "hideWord" : "hide")}
      onPointerDown={(e) => {
        if (!e.isPrimary || e.button !== 0) return;
        held.current = false;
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
        if (!held.current || !e.detail) change(show, false);
        held.current = false;
      }}
    >
      {show ? (
        <span className="flex h-10 items-center gap-1.5 rounded-full bg-primary-container ps-3 pe-4 font-medium text-on-primary-container transition-transform group-active:scale-96">
          <Plus size={20} aria-hidden />
          {t(byWord ? "nextWord" : "nextAyah")}
        </span>
      ) : (
        <span className="grid size-10 place-items-center rounded-full bg-secondary text-primary transition-transform group-active:scale-96">
          <Minus size={20} aria-hidden />
        </span>
      )}
    </button>
  );
}

/** The reader keys this component by page. Only saved progress and preferences survive a page turn. */
export function Practice({ page, catalog, goTo, onExit, onIndex, onSettings, entering }: Props) {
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
  const [reciting, setReciting] = useState(false);
  const [current, setCurrent] = useState<number>();
  const [warnings, setWarnings] = useState(new Set<number>());

  useEffect(() => {
    const active = timers.current;
    return () => {
      for (const id of active.values()) clearTimeout(id);
    };
  }, []);

  function peek(key: number) {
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
  function change(show: boolean, all = false) {
    setPeeks(new Set());
    setShown((prior) =>
      all ? new Set(show ? words.map((w) => w.key) : []) : step(words, prior, show, byWord),
    );
  }
  const gestures = useGestures({
    peek,
    choose: setChoice,
    compare: setComparison,
    toggleMark: (key) => mark(key, page.page, marks[key] ? undefined : color),
    toggleAyah: (ayah) => {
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
    reveal: (keys) => setShown((prior) => visibility(prior, keys, true)),
  });

  // The words are drawn from the line images, which a page drawn with its font has not decoded yet.
  const images = useLineImages(page);
  // The eye hides a page that shows every word and shows any other whole, as the hold of ＋ and − does.
  const whole = words.length > 0 && words.every((w) => shown.has(w.key));
  const surah = catalog.surahs[(page.surahs[0] ?? 0) - 1]?.name;
  const number = formatNumber(page.page);
  return (
    <>
      {/* The mode's only top bar: the reader hides its own in practice (reader.tsx), and its heading stays for
          screen readers alone. */}
      <div className="flex shrink-0 justify-center px-1 pt-[env(safe-area-inset-top)]">
        <div className="flex h-12 w-full max-w-lg items-center gap-1">
          {/* Leaving the page, by ✕ or the index, would drop a take without asking: as in the apps, both wait for
              its end. */}
          <button
            type="button"
            className="icon-btn"
            aria-label={t("exit")}
            disabled={reciting}
            onClick={onExit}
          >
            <X aria-hidden />
          </button>
          <p className="min-w-0 flex-1 truncate text-center font-medium text-primary">
            {surah ? t("place", { surah, page: number }) : reader("page", { page: number })}
          </p>
          <button
            type="button"
            className={whole ? "icon-btn tonal" : "icon-btn"}
            aria-label={t("showPage")}
            aria-pressed={whole}
            disabled={!words.length || reciting}
            onClick={() => change(!whole, true)}
          >
            {/* As in the apps: one name, pressed while the whole page shows, and the icon says the state (an open eye
                while every word shows), not the action. */}
            {whole ? <Eye aria-hidden /> : <EyeOff aria-hidden />}
          </button>
          <button
            type="button"
            className="icon-btn"
            aria-label={t("index")}
            disabled={reciting}
            onClick={onIndex}
          >
            <IndexIcon aria-hidden />
          </button>
        </div>
      </div>
      <div
        className="practice-stage grid min-h-0 flex-1 touch-none place-items-center select-none"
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
                mistake: warnings.has(key),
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
      {!reciting && (
        <div className="settles flex shrink-0 items-center justify-center gap-2 pt-1">
          <StepButton show byWord={byWord} change={change} />
          <StepButton show={false} byWord={byWord} change={change} />
        </div>
      )}
      <div className="flex shrink-0 justify-center px-3 pt-1 pb-[max(0.75rem,env(safe-area-inset-bottom))]">
        <div className="flex min-h-15 w-full max-w-lg items-center gap-1 rounded-[1.875rem] bg-(--bars) px-2">
          {reciting ? (
            <div className="w-full ps-2">
              <Recitation
                catalog={catalog}
                words={words}
                onHints={(capture) => {
                  hints.current = capture;
                }}
                onClose={() => {
                  setReciting(false);
                  setCurrent(undefined);
                  setWarnings(new Set());
                }}
                onShow={(keys, show) => setShown((prior) => visibility(prior, keys, show))}
                onTint={setCurrent}
                onWarnings={setWarnings}
              />
            </div>
          ) : (
            <>
              <button
                type="button"
                className="primary-btn"
                disabled={!words.length}
                onClick={() => {
                  setPeeks(new Set());
                  setReciting(true);
                }}
              >
                <Mic aria-hidden />
                {t("reciteShort")}
              </button>
              <div className="flex-1" />
              <button
                type="button"
                className="icon-btn"
                aria-label={t("previous")}
                disabled={page.page <= 1}
                onClick={() => goTo(page.page - 1)}
              >
                <ChevronLeft className="rtl:rotate-180" aria-hidden />
              </button>
              <button
                type="button"
                className="icon-btn"
                aria-label={t("next")}
                disabled={page.page >= 604}
                onClick={() => goTo(page.page + 1)}
              >
                <ChevronRight className="rtl:rotate-180" aria-hidden />
              </button>
              <span aria-hidden className="mx-1 h-6 w-px bg-border" />
              <button
                type="button"
                className="icon-btn"
                aria-label={training("tools")}
                onClick={() => setTools("tools")}
              >
                <LayoutGrid aria-hidden />
              </button>
            </>
          )}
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
