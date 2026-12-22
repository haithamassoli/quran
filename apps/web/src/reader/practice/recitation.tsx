import type { ErrorClass, MemorizationPassage } from "@tilawa/core";
import { Mic, Square, TriangleAlert } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { Sheet } from "../sheet";
import type { Catalog, Word } from "../types";
import { observedKeys, passages, printedKey } from "./exercise";
import { reportNote, TakeMetrics } from "./metrics";
import type { Result } from "./progress";
import { type Failure, type Sdk, startTake } from "./reciter";
import { noteLabel, Review } from "./results";
import { usePracticeSettings } from "./settings";

type Phase = "choose" | "preparing" | "listening" | "finishing" | "review";
interface RecitationProps {
  words: Word[];
  children?: ReactNode;
  onHints: (capture: (key: number) => boolean) => void;
  catalog: Catalog;
  onClose: () => void;
  onShow: (keys: number[], visible: boolean) => void;
  onTint: (key?: number) => void;
  onWarnings: (keys: Set<number>) => void;
}

export function Recitation({
  words,
  children,
  onHints,
  catalog,
  onClose,
  onShow,
  onTint,
  onWarnings,
}: RecitationProps) {
  const t = useTranslations("Practice");
  const choices = passages(words);
  const [selection, setSelection] = useState(choices[0]);
  const [sdk, setSdk] = useState<Sdk>();
  const [phase, setPhase] = useState<Phase>("choose");
  const [error, setError] = useState<Failure>();
  const [progress, setProgress] = useState(0);
  const [heard, setHeard] = useState<Word>();
  const [note, setNote] = useState<{ word: Word; kind: ErrorClass }>();
  const [result, setResult] = useState<Result>();
  const { track } = usePracticeSettings();
  const metrics = useRef<TakeMetrics | undefined>(undefined);
  const take = useRef<ReturnType<typeof startTake> | undefined>(undefined);

  useEffect(() => {
    let cancelled = false;
    import("@tilawa/core/web").then(
      (value) => {
        if (!cancelled) setSdk(value);
      },
      () => {
        if (!cancelled) setError("loadError");
      },
    );
    return () => {
      cancelled = true;
      take.current?.cancel();
    };
  }, []);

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

  // A note takes the place of the ayah in the bar for a few seconds; its line stays under the word.
  useEffect(() => {
    if (!note) return;
    const timer = setTimeout(() => setNote(undefined), 4000);
    return () => clearTimeout(timer);
  }, [note]);

  function start(sdk: Sdk, passage: MemorizationPassage, repeated: number[] = []) {
    const section = words.filter(
      (w) => w.surah === passage.surah && w.ayah >= passage.fromAyah && w.ayah <= passage.toAyah,
    );
    const keys = section.map((w) => w.key);
    const notes = new Map<string, { word: Word; kind: ErrorClass }>();
    const log = new TakeMetrics();
    metrics.current = log;
    setPhase("preparing");
    take.current = startTake(sdk, passage, {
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
          if (event.withdrawn)
            onShow(
              event.withdrawn.map(printedKey).filter((key) => keys.includes(key)),
              false,
            );
          const current = span.at(-1);
          if (!current) return;
          onShow(span, true);
          setHeard(section.find((word) => word.key === current));
          onTint(current);
        }
        if (event.type === "checker") {
          const word = section.find((w) => w.key === printedKey(event.location));
          if (event.state === "confirmed" && word) {
            const found = { word, kind: event.errorClass };
            notes.set(event.id, found);
            setNote(found);
          } else if (!notes.delete(event.id)) return;

          onWarnings(new Set(Array.from(notes.values(), (note) => note.word.key)));
        }
      },
      review: () => {
        setResult(log.result(passage, notes.values()));
        setPhase("review");
      },
    });
  }

  if (error || phase === "review") {
    function reset() {
      onWarnings(new Set());
      onTint();
      setHeard(undefined);
      setNote(undefined);
      setResult(undefined);
      setProgress(0);
      setError(undefined);
      setPhase("choose");
      if (!sdk) import("@tilawa/core/web").then(setSdk, () => setError("loadError"));
    }
    return (
      <Sheet title={t(error ? "title" : "review")} onClose={onClose}>
        <div className="space-y-4 p-5">
          {error ? (
            <p role="alert">{t(error)}</p>
          ) : (
            result && (
              <Review
                result={result}
                words={words}
                catalog={catalog}
                retry={() => {
                  const heard = Array.from(metrics.current?.heardAyahs ?? [], (key) => key * 1000);
                  reset();
                  if (sdk && selection) start(sdk, selection, heard);
                }}
              />
            )
          )}
          <div className="flex justify-end gap-2">
            <button type="button" className="pill" onClick={onClose}>
              {t("done")}
            </button>
            {error && (
              <button type="button" className="primary-btn" onClick={reset}>
                {t("retry")}
              </button>
            )}
          </div>
        </div>
      </Sheet>
    );
  }
  if (phase === "choose" && selection) {
    const name = (id: number) =>
      t("surah", { name: catalog.surahs[id - 1]?.name ?? formatNumber(id) });
    const range = choices.find((p) => p.surah === selection.surah) ?? selection;
    const values = Array.from(
      { length: range.toAyah - range.fromAyah + 1 },
      (_, i) => range.fromAyah + i,
    );
    return (
      <Sheet title={t("title")} onClose={onClose}>
        <div className="p-5">
          <p>{t("intro")}</p>
          <div className="my-5 flex flex-wrap items-center gap-2">
            <select
              className="pill"
              aria-label={name(selection.surah)}
              value={selection.surah}
              disabled={choices.length === 1}
              onChange={(e) =>
                setSelection(choices.find((c) => c.surah === Number(e.target.value)))
              }
            >
              {choices.map((item) => (
                <option key={item.surah} value={item.surah}>
                  {name(item.surah)}
                </option>
              ))}
            </select>
            {(["from", "to"] as const).map((side) => {
              const field = side === "from" ? "fromAyah" : "toAyah";
              const label = (value: number) => t(side, { value: formatNumber(value) });
              return (
                <select
                  key={side}
                  className="pill"
                  aria-label={label(selection[field])}
                  value={selection[field]}
                  onChange={(e) => setSelection({ ...selection, [field]: Number(e.target.value) })}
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
            {t("privacy")}{" "}
            <a
              className="underline"
              href="https://github.com/yazinsai/tilawa/blob/v2.4.0/NOTICE.md"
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
      <span role="status" className="line-clamp-2 min-w-0 flex-1 leading-tight">
        {listening && note ? (
          <span className="block text-sm">
            <span className="flex items-center gap-1 font-medium text-destructive">
              <TriangleAlert size={16} className="shrink-0" aria-hidden />
              <span className="truncate">{t(noteLabel(reportNote(note.word.key, note.kind)))}</span>
            </span>
            <span className="block truncate text-muted-foreground">
              {t("noteAt", {
                ayah: formatNumber(note.word.ayah),
                word: formatNumber(note.word.word),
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
      {listening ? (
        <button
          type="button"
          className="primary-btn"
          aria-label={t("stop")}
          onClick={() => {
            onHints(() => false);
            metrics.current?.stop();
            setPhase("finishing");
            void take.current?.stop();
          }}
        >
          <Square aria-hidden />
          {t("stopShort")}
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
