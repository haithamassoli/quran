import type { CheckerEvent, ErrorClass, MemorizationPassage } from "@tilawa/core";
import { Mic, Square, TriangleAlert } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useEffectEvent, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { checkClasses, recitationMadd, recitationSlip } from "@/lib/quran";
import { type Graded, recordTake, TakeGrades } from "../hifz/grades";
import type { Recitation as Recorded } from "../hifz/model";
import { takePairs } from "../hifz/pairs";
import { hifzRecord, unitsOfPages } from "../hifz/store";
import { takenUnits } from "../hifz/take";
import { notify } from "../notice";
import { Sheet } from "../sheet";
import { type Heard, loadTableOfAyahs, type SimilarTable } from "../similar/table";
import type { Catalog, ReaderPage, Word } from "../types";
import { createChime } from "./chime";
import { observedKeys, passages, printedKey, withdrawnKeys } from "./exercise";
import {
  type Covered,
  missedAyahs,
  missedNotes,
  missedWords,
  mistakenWords,
  type Place,
  pageResults,
  reportNote,
  TakeMetrics,
} from "./metrics";
import { TakePlayer } from "./player";
import type { Result } from "./progress";
import { type Failure, type Sdk, startTake } from "./reciter";
import type { Recording } from "./recorder";
import { noteLabel, Review, type TakeNote } from "./results";
import { usePracticeSettings } from "./settings";
import { createFelt, keepNote, Suspicions } from "./suspicions";
import { Teacher, type Turn } from "./teacher";

type Phase = "choose" | "preparing" | "listening" | "finishing" | "review";
/** Without its `event` a note is not certain yet: it says «ربما», and stays out of the review. */
interface LiveNote {
  word: Word;
  kind: ErrorClass;
  event?: CheckerEvent;
}
/** A finished take, with every note it ended on: what the reader dismisses is left out as it is counted. */
interface Ended {
  result: Result;
  notes: TakeNote[];
  covered: Covered[];
  recording?: Recording;
  place?: Place;
  heard: Heard;
  /** What it says of the pages in «حفظي», once the reader has one. */
  graded?: Graded;
  hints: ReadonlySet<number>;
  /** The table and the ayahs for the places it mixed, `undefined` without them; the result does not wait for them. */
  table: Promise<SimilarTable | undefined>;
  /** Keeps those in «حفظي». */
  keepPairs: ReturnType<typeof takePairs>;
}
/** The words to underline. A dashed one may still be taken back. */
export type Warnings = ReadonlyMap<number, "solid" | "dashed">;
const certain = (keys: number[]): Warnings => new Map(keys.map((key) => [key, "solid"]));

interface RecitationProps {
  words: Word[];
  /** The pages [words] are on, whole: a take that covers one gives it a result in the map. */
  pages: Pick<ReaderPage, "page" | "words">[];
  /** Offer the whole of [words] first, not their first surah: a page is tested as one, from the map. */
  whole?: boolean;
  /** What to recite when it is settled already: a step of today's portion. */
  passage?: MemorizationPassage;
  /** Begins at once: the reader has read about the take and started one already on this visit. */
  auto?: boolean;
  /** What «حفظي» holds of the take, again after each change made to it in the review. */
  onRecorded?: (recitations: Recorded[]) => void;
  children?: ReactNode;
  onHints: (capture: (key: number) => boolean) => void;
  catalog: Catalog;
  onClose: () => void;
  onShow: (keys: number[], visible: boolean) => void;
  onTint: (key?: number) => void;
  /** Where the reader is, or has to go back to: also while the take waits at a word and none is tinted. */
  onPlace?: (key?: number) => void;
  onWarnings: (warnings: Warnings) => void;
}

export function Recitation({
  words,
  pages,
  whole,
  passage: settled,
  auto,
  onRecorded,
  children,
  onHints,
  catalog,
  onClose,
  onShow,
  onTint,
  onPlace,
  onWarnings,
}: RecitationProps) {
  const t = useTranslations("Practice");
  const hifz = useTranslations("Hifz");
  const storage = useTranslations("Navigation");
  const choices = passages(words);
  // Without a passage the take is of the whole page, which with several surahs is none the engine can be told.
  const [selection, setSelection] = useState(
    settled ?? (whole && choices.length > 1 ? undefined : choices[0]),
  );
  const [sdk, setSdk] = useState<Sdk>();
  const [phase, setPhase] = useState<Phase>("choose");
  const [error, setError] = useState<Failure>();
  const [progress, setProgress] = useState(0);
  const [heard, setHeard] = useState<Word>();
  const [note, setNote] = useState<LiveNote>();
  const [ended, setEnded] = useState<Ended>();
  const [recorded, setRecorded] = useState<Recorded[]>([]);
  /** «حفظي» holds a pair this take mixed. */
  const [mixed, setMixed] = useState(false);
  const [dismissed, setDismissed] = useState<ReadonlySet<string>>(new Set());
  /** The reader has a copy of the recording. */
  const [kept, setKept] = useState(false);
  /** They are asked whether to close the review without one. */
  const [leaving, setLeaving] = useState(false);
  /** «وضع المعلّم»: the word the take waits at. */
  const [stopped, setStopped] = useState<Word>();
  const skip = useRef(() => {});
  const finish = useRef(() => {});
  const [chime] = useState(createChime);
  const { track, settle, checks = [], teacher: teaches, vibration = true } = usePracticeSettings();
  const metrics = useRef<TakeMetrics | undefined>(undefined);
  const take = useRef<ReturnType<typeof startTake> | undefined>(undefined);

  const ready = useEffectEvent((sdk: Sdk) => {
    if (auto) start(sdk, settled);
  });
  useEffect(() => {
    let cancelled = false;
    import("@tilawa/core/web").then(
      (value) => {
        if (cancelled) return;
        setSdk(value);
        ready(value);
      },
      () => {
        if (!cancelled) setError("loadError");
      },
    );
    return () => {
      cancelled = true;
      take.current?.cancel();
      chime.close();
    };
  }, [chime]);

  useEffect(() => {
    if (phase === "choose" || phase === "review" || error) return;
    const interrupt = () => {
      if (document.hidden) {
        take.current?.cancel();
        onClose();
      }
    };
    document.addEventListener("visibilitychange", interrupt);
    return () => document.removeEventListener("visibilitychange", interrupt);
  }, [phase, error, onClose]);

  // A reader recites without touching the page, and a page the screen hides has its microphone taken away. Where the
  // browser has no such lock the screen dims as always.
  useEffect(() => {
    if (phase !== "listening" || error) return;
    const lock = navigator.wakeLock?.request("screen").catch(() => undefined);
    return () => void lock?.then((held) => held?.release());
  }, [phase, error]);

  // A note takes the place of the ayah in the bar for a few seconds; its line stays under the word.
  useEffect(() => {
    if (!note) return;
    const timer = setTimeout(() => setNote(undefined), 4000);
    return () => clearTimeout(timer);
  }, [note]);

  function start(sdk: Sdk, passage: MemorizationPassage | undefined, repeated: number[] = []) {
    const section = passage
      ? words.filter(
          (w) =>
            w.surah === passage.surah && w.ayah >= passage.fromAyah && w.ayah <= passage.toAyah,
        )
      : words;
    const keys = section.map((w) => w.key);
    const notes = new Map<string, LiveNote>();
    const log = new TakeMetrics();
    metrics.current = log;
    const teacher = teaches ? new Teacher() : undefined;
    // The teacher weighs its own. Without it, what was left out is a note soon after, not ayahs later.
    const suspicions = teacher ? undefined : new Suspicions();
    const isFelt = createFelt(Boolean(teacher));
    if (teacher) chime.prepare();
    // The words the voice uncovered, and those it reached while the take waits at a missed one.
    const voiced = new Set<number>();
    const held = new Set<number>();
    /** What the voice read last, also past the word the take waits at. */
    let last: number[] = [];
    let located = false;
    const uncover = (words: number[]) => {
      for (const key of words) voiced.add(key);
      onShow(words, true);
    };
    const warn = () => {
      const sure = Array.from(notes.values()).filter((note) => note.event);
      onWarnings(
        new Map([
          ...Array.from(notes.values(), (note) => [note.word.key, "dashed"] as const),
          ...certain([...sure.map((note) => note.word.key), ...(teacher?.missed.keys() ?? [])]),
        ]),
      );
    };
    const obey = (turn: Turn) => {
      if (!turn) return;
      const stop = teacher?.stop?.word;
      if (stop !== undefined) {
        const before = [...held].filter((key) => key < stop);
        for (const key of before) held.delete(key);
        uncover(before);
        const beyond = [...voiced].filter((key) => key >= stop);
        for (const key of beyond) {
          voiced.delete(key);
          held.add(key);
        }
        onShow(beyond, false);
        // The current word is always drawn: past the missed one it would tell the reader what to read.
        onTint();
        onPlace?.(stop);
        setNote(undefined);
        chime.stop(vibration);
      } else {
        if (turn === "released") uncover([...held]);
        held.clear();
        // The voice may already be on the next page, or say nothing more: show where it was last.
        uncover(last);
        onTint(located ? last.at(-1) : undefined);
        onPlace?.(last.at(-1));
      }
      setStopped(section.find((word) => word.key === stop));
      warn();
    };
    let finishing = false;
    finish.current = () => {
      finishing = true;
      teacher?.finish();
    };
    const addNote = (id: string, key: number, kind: ErrorClass, event?: CheckerEvent) => {
      const word = section.find((word) => word.key === key);
      if (!word) return;
      const found = { word, kind, event };
      const kept = keepNote(notes, id, found);
      // The one on screen may have gone for it.
      setNote((note) => (note && [...notes.values()].includes(note) ? note : undefined));
      if (!kept) return warn();
      // The teacher has already said so, for longer than a note stays.
      if (!teacher?.missed.has(key)) setNote(found);
      if (!finishing && isFelt({ word: key, kind }) && vibration) chime.nudge();
      warn();
    };
    skip.current = () => {
      if (!teacher?.stop) return;
      held.add(teacher.stop.word);
      teacher.skip();
      obey("released");
    };
    setPhase("preparing");
    const options = { passage, checks: checkClasses(checks), record: true };
    take.current = startTake(sdk, options, {
      progress: setProgress,
      failed: (error) => {
        onHints(() => false);
        setError(error);
      },
      listening: () => {
        log.start();
        if (repeated.length) track("repeat", ...repeated);
        onHints((key) => {
          if (!keys.includes(key)) return false;
          log.hints.add(key);
          return true;
        });
        onShow(keys, false);
        setPhase("listening");
      },
      event: (event) => {
        if (event.type === "position") {
          const span =
            event.state === "locked" && event.observed[0]
              ? observedKeys(keys, event.observed[0])
              : [];
          log.observe(event, span);
          if (event.withdrawn) {
            const withdrawn = withdrawnKeys(event.withdrawn).filter((key) => keys.includes(key));
            for (const key of withdrawn) held.delete(key);
            last = last.filter((key) => !withdrawn.includes(key));
            onShow(withdrawn, false);
          }
          located = event.state === "locked";
          if (!located) (teacher ?? suspicions)?.lost();
          const [first, current] = [span[0], span.at(-1)];
          if (!first || !current) return;
          // A held lock repeats where the last one was.
          if (event.hold !== "start") {
            last = span;
            obey(teacher?.heard(first, current));
            if (suspicions?.move(current)) {
              for (const { id, word, kind } of suspicions.overdue(current)) {
                if (!notes.has(id)) addNote(id, word, kind);
              }
            }
          }
          const limit = teacher?.stop?.word ?? Number.POSITIVE_INFINITY;
          for (const key of span) if (key >= limit) held.add(key);
          uncover(span.filter((key) => key < limit));
          setHeard(section.find((word) => word.key === current));
          onTint(current < limit ? current : undefined);
          onPlace?.(Math.min(current, limit));
        }
        if (event.type === "checker") {
          const word = section.find((w) => w.key === printedKey(event.location));
          if (word) {
            obey(teacher?.check(event, word.key));
            suspicions?.check(event, word.key);
          }
          const { id, errorClass: kind } = event;
          const shown = notes.get(id);
          if (word && event.state === "confirmed") addNote(id, word.key, kind, event);
          else if (word && event.state === "suspected" && event.due) addNote(id, word.key, kind);
          else {
            const same = shown?.word === word && shown?.kind === kind;
            // Withdrawn, or in doubt again about something else.
            if (!(event.state === "suspected" && same) && notes.delete(id)) {
              setNote((note) => (note === shown ? undefined : note));
              warn();
            }
          }
        }
      },
      review: (recording) => {
        const found = Array.from(notes).flatMap(([id, { word, kind, event }]): TakeNote[] => {
          if (!event) return [];
          const { surah, ayah } = event.location;
          const slip = recitationSlip(kind, event.expected, event.observed);
          const sounds = slip && { expected: slip.expected, heard: slip.heard ?? undefined };
          const madd = recitationMadd(event.madd?.rule, event.madd?.held, surah, ayah);
          const length = madd && { madd: madd.rule, held: madd.held };
          return [{ id, note: { ...reportNote(word.key, kind), ...sounds, ...length } }];
        });
        const missed = missedNotes(
          teacher?.missed.values() ?? [],
          found.map(({ note }) => note),
        );
        for (const note of missed) found.push({ id: `missed-${note.key}`, note });
        found.sort((a, b) => a.note.key - b.note.key);
        const all = found.map(({ note }) => note);
        // What Tilawa never decided on goes from the page too.
        onWarnings(certain(all.map((note) => note.key)));
        const result = log.result(passage, all);
        const covered = log.covered(pages, all);
        // Before the pages are settled: the first record is made of them, and would know this one already.
        const known = hifzRecord();
        // Also before there is a plan: what is recited until then is what one starts from.
        const graded: Graded = {
          taken: takenUnits(
            pages.flatMap((page) => page.words),
            pages.flatMap(({ page }) => unitsOfPages(page)),
            log.reached(all),
            known,
          ),
          at: result.date,
          chose: {},
          added: false,
        };
        const hints = new Set(log.hints);
        settle(result, pageResults(covered, all, result.date));
        setStopped(undefined);
        const ended: Ended = {
          result,
          notes: found,
          covered,
          recording,
          place: log.place,
          heard: log.read,
          graded,
          hints,
          table: loadTableOfAyahs().catch(() => undefined),
          keepPairs: takePairs(result.date),
        };
        setEnded(ended);
        keep(ended, all, result.seconds);
        setPhase("review");
      },
    });
  }

  /** The result as the reader left it: what they [dismissed] counts nowhere. */
  const standing = (dismissed: ReadonlySet<string>) =>
    ended?.notes.filter(({ id }) => !dismissed.has(id)).map(({ note }) => note) ?? [];

  /** What is known of the take goes into «حفظي», in the place of what it said before. */
  function keep(
    { graded, hints, heard, table, keepPairs }: Ended,
    notes: Result["notes"],
    seconds?: number,
  ) {
    // Also when the review is closed before the table is here. The calls of one take are answered in their order.
    void table.then((table) => {
      if (!table) return;
      const slips = table.slips(heard, mistakenWords(notes));
      const { mixed, saved } = keepPairs(slips.map(({ info }) => info));
      setMixed(mixed);
      if (!saved) notify(storage("storageError"));
    });
    if (!graded) return;
    const wrong = new Set([...missedWords(notes), ...hints]);
    // The time is of the whole take: it says how long a page takes only when all of it counted.
    const all = graded.taken.every(({ unknown }) => !unknown);
    const { recitations, saved } = recordTake(graded, wrong, all ? seconds : undefined);
    setRecorded(recitations);
    onRecorded?.(recitations);
    if (!saved) notify(storage("storageError"));
  }

  /** «ليس خطأً», and «تراجع»: the page, a saved copy of the result and the map follow at once. */
  function toggle(id: string) {
    if (!ended) return;
    const next = new Set(dismissed);
    if (!next.delete(id)) next.add(id);
    const notes = standing(next);
    setDismissed(next);
    onWarnings(certain(notes.map((note) => note.key)));
    const { result, covered } = ended;
    settle({ ...result, notes }, pageResults(covered, notes, result.date));
    keep(ended, notes);
  }

  if (error || phase === "review") {
    function reset() {
      onWarnings(new Map());
      onTint();
      onPlace?.();
      setHeard(undefined);
      setNote(undefined);
      setStopped(undefined);
      setEnded(undefined);
      setRecorded([]);
      setMixed(false);
      setDismissed(new Set());
      setKept(false);
      setLeaving(false);
      setProgress(0);
      setError(undefined);
      setPhase("choose");
      if (!sdk) import("@tilawa/core/web").then(setSdk, () => setError("loadError"));
    }
    if (error || !ended)
      return (
        <Sheet title={t("title")} onClose={onClose}>
          <div className="space-y-4 p-5">
            {error && <p role="alert">{t(error)}</p>}
            <div className="flex justify-end">
              <button type="button" className="primary-btn" onClick={reset}>
                {t("retry")}
              </button>
            </div>
          </div>
        </Sheet>
      );
    // Closing the review deletes the voice, and a sheet is easily closed by accident: asked before it is lost.
    const unsaved = Boolean(ended.recording) && !kept;
    const { graded } = ended;
    return (
      <Sheet
        title={t("review")}
        stays={unsaved}
        onClose={() => (unsaved ? setLeaving(true) : onClose())}
      >
        <Review
          result={{ ...ended.result, notes: standing(dismissed) }}
          words={words}
          catalog={catalog}
          take={{
            notes: ended.notes,
            place: ended.place,
            player: ended.recording && (
              <TakePlayer
                recording={ended.recording}
                quiet={leaving}
                onSaved={() => setKept(true)}
              />
            ),
            grades: (
              <>
                {graded && graded.taken.length > 0 && (
                  <section>
                    <h3 className="mb-2 px-1 font-semibold">{hifz("take.title")}</h3>
                    <TakeGrades
                      catalog={catalog}
                      graded={graded}
                      recitations={recorded}
                      onChange={(graded) => {
                        const next = { ...ended, graded };
                        setEnded(next);
                        keep(next, standing(dismissed));
                      }}
                    />
                  </section>
                )}
                {settled && !recorded.length && ended.result.verses > 0 && (
                  <p className="hifz-card">{hifz("take.partial")}</p>
                )}
              </>
            ),
            heard: ended.heard,
            table: ended.table,
            mixed,
            dismissed,
            toggle,
            retry: () => {
              // Reciting a passage again is no sign of weakness; going back to an ayah that went wrong in it is.
              const wrong = missedAyahs(standing(dismissed));
              reset();
              if (sdk)
                start(
                  sdk,
                  selection,
                  wrong.map((key) => key * 1000),
                );
            },
            another: settled ? undefined : reset,
          }}
        />
        {leaving && (
          // `stays`, for its Escape: a dialog left to the browser takes the review under it along.
          <Sheet title={t("deleteRecordingTitle")} onClose={() => setLeaving(false)} stays>
            <div className="space-y-5 p-5">
              <p>{t("deleteRecordingText")}</p>
              <div className="flex flex-wrap justify-end gap-2">
                <button type="button" className="pill" onClick={() => setLeaving(false)}>
                  {t("backToReview")}
                </button>
                <button type="button" className="pill text-destructive" onClick={onClose}>
                  {t("deleteRecording")}
                </button>
              </div>
            </div>
          </Sheet>
        )}
      </Sheet>
    );
  }
  if (phase === "choose") {
    const name = (id: number) =>
      t("surah", { name: catalog.surahs[id - 1]?.name ?? formatNumber(id) });
    const range = choices.find((p) => p.surah === selection?.surah);
    const values = range
      ? Array.from({ length: range.toAyah - range.fromAyah + 1 }, (_, i) => range.fromAyah + i)
      : [];
    return (
      <Sheet title={t("title")} onClose={onClose}>
        <div className="p-5">
          <p>{t("intro")}</p>
          <div className="my-5 flex flex-wrap items-center gap-2">
            <select
              className="pill"
              aria-label={selection ? name(selection.surah) : t("wholePage")}
              value={selection?.surah ?? 0}
              disabled={choices.length === 1}
              onChange={(e) =>
                setSelection(choices.find((c) => c.surah === Number(e.target.value)))
              }
            >
              {choices.length > 1 && <option value={0}>{t("wholePage")}</option>}
              {choices.map((item) => (
                <option key={item.surah} value={item.surah}>
                  {name(item.surah)}
                </option>
              ))}
            </select>
            {selection &&
              (["from", "to"] as const).map((side) => {
                const field = side === "from" ? "fromAyah" : "toAyah";
                const label = (value: number) => t(side, { value: formatNumber(value) });
                return (
                  <select
                    key={side}
                    className="pill"
                    aria-label={label(selection[field])}
                    value={selection[field]}
                    onChange={(e) =>
                      setSelection({ ...selection, [field]: Number(e.target.value) })
                    }
                  >
                    {values
                      .filter((n) =>
                        side === "from" ? n <= selection.toAyah : n >= selection.fromAyah,
                      )
                      .map((n) => (
                        <option value={n} key={n}>
                          {label(n)}
                        </option>
                      ))}
                  </select>
                );
              })}
          </div>
          <p className="text-sm text-muted-foreground">
            {t("takePrivacy")}{" "}
            <a
              className="underline"
              href="https://github.com/yazinsai/tilawa/blob/v2.5.1/NOTICE.md"
              target="_blank"
              rel="noreferrer"
            >
              {t("credits")}
            </a>
          </p>
          <div className="mt-5 flex justify-end gap-2">
            <button type="button" className="pill" onClick={onClose}>
              {t("cancel")}
            </button>
            <button
              type="button"
              className="primary-btn"
              disabled={!sdk}
              onClick={() => sdk && start(sdk, selection)}
            >
              <Mic size={18} aria-hidden />
              {t(sdk ? "start" : "preparing")}
            </button>
          </div>
        </div>
      </Sheet>
    );
  }

  const name = heard && catalog.surahs[heard.surah - 1]?.name;
  const listening = phase === "listening";
  // A stop is a note that stays until the reader has gone back.
  const place = stopped ?? note?.word;
  const label = stopped
    ? "again"
    : note && (note.event ? noteLabel(reportNote(note.word.key, note.kind)) : "due");
  const bar = (
    <div className="flex w-full min-w-0 items-center gap-2.5">
      {/* An indicator, not the level of the voice. The status beside it says the same in words. */}
      <span aria-hidden="true" className="take-tile" data-listening={listening ? "" : undefined}>
        <i />
        <i />
        <i />
        <i />
        <i />
      </span>
      <span role="status" className="-mb-1 line-clamp-2 min-w-0 flex-1 pb-1 leading-tight">
        {listening && place && label ? (
          <span className="block text-sm">
            <span className="flex items-center gap-1 font-medium text-destructive">
              <TriangleAlert size={16} className="shrink-0" aria-hidden />
              <span className="truncate">{t(label)}</span>
            </span>
            <span className="block truncate text-muted-foreground">
              {t("noteAt", {
                ayah: formatNumber(place.ayah),
                word: formatNumber(place.word),
              })}
            </span>
          </span>
        ) : listening ? (
          heard ? (
            t("at", { surah: name ?? "", ayah: formatNumber(heard.ayah) })
          ) : (
            t("listening")
          )
        ) : phase === "finishing" ? (
          t("finishing")
        ) : progress > 0 && progress < 100 ? (
          t("loading", { percent: formatNumber(progress) })
        ) : (
          t("preparing")
        )}
      </span>
      {listening && stopped && (
        <button type="button" className="pill tonal" onClick={() => skip.current()}>
          {t("skip")}
        </button>
      )}
      {listening ? (
        <button
          type="button"
          className="primary-btn"
          aria-label={t("stop")}
          onClick={() => {
            onHints(() => false);
            metrics.current?.stop();
            finish.current();
            setPhase("finishing");
            void take.current?.stop();
          }}
        >
          <Square aria-hidden />
          {/* Beside «تجاوز» its word would leave none of the bar for the place to go back to. */}
          {!stopped && t("stopShort")}
        </button>
      ) : (
        <button type="button" className="pill" onClick={onClose}>
          {t("cancel")}
        </button>
      )}
    </div>
  );
  return children ? (
    <Sheet title={t("recite")} onClose={onClose}>
      {children}
      <div className="p-3">{bar}</div>
    </Sheet>
  ) : (
    bar
  );
}
