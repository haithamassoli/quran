import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@aywabayan/ui/components/dropdown-menu";
import {
  BookOpen,
  ChevronLeft,
  ChevronRight,
  Ellipsis,
  EyeOff,
  GraduationCap,
  Highlighter,
  List,
  LogOut,
  Mic,
  Minus,
  Pause,
  Play,
  Plus,
  Settings,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { Mushaf } from "../mushaf";
import { Retry, useLineImages } from "../pages";
import type { Catalog, GoTo, ReaderPage } from "../types";
import { ayahWords, step, visibility } from "./exercise";
import { type Choice, useGestures } from "./gestures";
import { MarkPopover, Marks } from "./marks";
import { Recitation } from "./recitation";
import { Pace, usePracticeSettings } from "./settings";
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
      className="primary-btn h-11 w-12 shrink-0 touch-manipulation px-0 select-none"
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
      {show ? <Plus size={22} /> : <Minus size={22} />}
    </button>
  );
}

/** The reader keys this component by page. Only saved progress and preferences survive a page turn. */
export function Practice({ page, catalog, goTo, onExit, onIndex, onSettings, entering }: Props) {
  const t = useTranslations("Practice");
  const training = useTranslations("Training");
  const [tools, setTools] = useState<"tools" | "review">();
  const hints = useRef<(key: number) => boolean>(() => false);
  const { byWord, color, seconds, marks, mark, track } = usePracticeSettings();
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
  const [playing, setPlaying] = useState(false);
  const similar = useTranslations("Similar");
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

  useEffect(() => {
    if (!playing || choice) return;
    const timer = window.setTimeout(() => {
      if (document.hidden) {
        setPlaying(false);
        return;
      }
      const next = step(words, shown, true, true);
      setShown(next);
      if (next === shown || next.size === words.length) setPlaying(false);
    }, seconds * 1000);
    return () => clearTimeout(timer);
  }, [playing, choice, words, shown, seconds]);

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
    setPlaying(false);
    setPeeks(new Set());
    setShown((prior) =>
      all ? new Set(show ? words.map((w) => w.key) : []) : step(words, prior, show, byWord),
    );
  }
  const gestures = useGestures({
    peek,
    choose: setChoice,
    compare: (ayah) => {
      setPlaying(false);
      setComparison(ayah);
    },
    toggleMark: (key) => mark(key, page.page, marks[key] ? undefined : color),
    toggleAyah: (ayah) => {
      setPlaying(false);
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
      setPlaying(false);
      setShown((prior) => visibility(prior, keys, true));
    },
  });

  // The words are drawn from the line images, which a page drawn with its font has not decoded yet.
  const images = useLineImages(page);
  return (
    <>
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
      <div className="flex shrink-0 justify-center border-t bg-(--bars) px-2 pt-2 pb-[max(0.5rem,env(safe-area-inset-bottom))]">
        <div className="flex min-h-11 w-full max-w-lg items-center gap-1">
          {reciting ? (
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
          ) : (
            <>
              <div className="flex flex-1 items-center justify-between gap-1 overflow-x-auto">
                {playing ? (
                  <div className="settles">
                    <Pace playing />
                  </div>
                ) : (
                  <>
                    <div className="settles flex gap-1">
                      <StepButton show byWord={byWord} change={change} />
                      <StepButton show={false} byWord={byWord} change={change} />
                    </div>
                    <button
                      type="button"
                      className="icon-btn text-primary"
                      aria-label={t("recite")}
                      disabled={!words.length}
                      onClick={() => {
                        setPeeks(new Set());
                        setReciting(true);
                      }}
                    >
                      <Mic />
                    </button>
                  </>
                )}
                <button
                  type="button"
                  className="icon-btn"
                  aria-label={t(playing ? "pause" : "auto")}
                  onClick={() => setPlaying(!playing)}
                >
                  {playing ? <Pause /> : <Play />}
                </button>
                <div className="flex">
                  <button
                    type="button"
                    className="icon-btn"
                    aria-label={t("previous")}
                    disabled={page.page <= 1}
                    onClick={() => goTo(page.page - 1)}
                  >
                    <ChevronLeft className="rtl:rotate-180" />
                  </button>
                  <button
                    type="button"
                    className="icon-btn"
                    aria-label={t("next")}
                    disabled={page.page >= 604}
                    onClick={() => goTo(page.page + 1)}
                  >
                    <ChevronRight className="rtl:rotate-180" />
                  </button>
                </div>
              </div>
              <DropdownMenu
                onOpenChange={(open) => {
                  if (open) setPlaying(false);
                }}
              >
                <DropdownMenuTrigger className="icon-btn" aria-label={t("menu")}>
                  <Ellipsis />
                </DropdownMenuTrigger>
                <DropdownMenuContent align="end" side="top" className="w-56 rounded-2xl p-2">
                  <DropdownMenuItem className="min-h-11" onClick={() => setTools("tools")}>
                    <GraduationCap />
                    {training("tools")}
                  </DropdownMenuItem>
                  <DropdownMenuItem className="min-h-11" onClick={onIndex}>
                    <List />
                    {t("index")}
                  </DropdownMenuItem>
                  <DropdownMenuItem className="min-h-11" onClick={() => setComparison(0)}>
                    <BookOpen />
                    {similar("title")}
                  </DropdownMenuItem>
                  <DropdownMenuItem className="min-h-11" onClick={() => setListing(true)}>
                    <Highlighter />
                    {t("marks")}
                  </DropdownMenuItem>
                  <DropdownMenuItem className="min-h-11" onClick={() => change(false, true)}>
                    <EyeOff />
                    {t("reset")}
                  </DropdownMenuItem>
                  <DropdownMenuItem className="min-h-11" onClick={onSettings}>
                    <Settings />
                    {t("settings")}
                  </DropdownMenuItem>
                  <DropdownMenuItem className="min-h-11" onClick={onExit}>
                    <LogOut className="rtl:rotate-180" />
                    {t("exit")}
                  </DropdownMenuItem>
                </DropdownMenuContent>
              </DropdownMenu>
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
