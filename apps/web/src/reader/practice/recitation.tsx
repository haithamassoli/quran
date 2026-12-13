import type { ErrorClass, MemorizationPassage } from "@tilawa/core";
import { Mic, Square } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { Sheet } from "../sheet";
import type { Catalog, Word } from "../types";
import { observedKeys, passages, printedKey } from "./exercise";
import { type Failure, type Sdk, startTake } from "./reciter";

type Phase = "choose" | "preparing" | "listening" | "finishing" | "review";
interface RecitationProps {
  words: Word[];
  catalog: Catalog;
  onClose: () => void;
  onShow: (keys: number[], visible: boolean) => void;
  onTint: (key?: number) => void;
  onWarnings: (keys: Set<number>) => void;
}

export function Recitation({
  words,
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
  const [warnings, setWarnings] = useState(new Map<string, { word: Word; kind: ErrorClass }>());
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

  function start(sdk: Sdk, passage: MemorizationPassage) {
    const section = words.filter(
      (w) => w.surah === passage.surah && w.ayah >= passage.fromAyah && w.ayah <= passage.toAyah,
    );
    const keys = section.map((w) => w.key);
    const notes = new Map<string, { word: Word; kind: ErrorClass }>();
    setPhase("preparing");
    take.current = startTake(sdk, passage, {
      progress: setProgress,
      failed: setError,
      listening: () => {
        onShow(keys, false);
        setPhase("listening");
      },
      event: (event) => {
        if (event.type === "position" && event.state === "locked" && event.observed[0]) {
          const span = observedKeys(keys, event.observed[0]);
          const current = span.at(-1);
          if (!current) return;
          if (event.withdrawn)
            onShow(
              event.withdrawn.map(printedKey).filter((key) => keys.includes(key)),
              false,
            );
          onShow(span, true);
          setHeard(section.find((word) => word.key === current));
          onTint(current);
        }
        if (event.type === "checker") {
          const word = section.find((w) => w.key === printedKey(event.location));
          if (event.state === "confirmed" && word)
            notes.set(event.id, { word, kind: event.errorClass });
          else if (!notes.delete(event.id)) return;
          setWarnings(new Map(notes));
          onWarnings(new Set(Array.from(notes.values(), (note) => note.word.key)));
        }
      },
      review: () => setPhase("review"),
    });
  }

  if (error || phase === "review") {
    const reasons: Partial<Record<ErrorClass, "skipped" | "added" | "missing">> = {
      skipped_passage: "skipped",
      added_word: "added",
      omitted_word: "missing",
    };
    return (
      <Sheet title={t(error ? "title" : "review")} onClose={onClose}>
        <div className="p-5">
          {error ? (
            <p role="alert">{t(error)}</p>
          ) : warnings.size ? (
            <>
              <p>{t("notes", { count: formatNumber(warnings.size) })}</p>
              {Array.from(warnings, ([id, { word, kind }]) => (
                <div key={id} className="border-b py-2">
                  <p className="quran-font text-2xl">{word.text}</p>
                  <p className="text-muted-foreground">
                    {t("note", {
                      ayah: formatNumber(word.ayah),
                      word: formatNumber(word.word),
                      reason: t(reasons[kind] ?? "wrong"),
                    })}
                  </p>
                </div>
              ))}
            </>
          ) : (
            <p>{t(heard ? "noNotes" : "unheard")}</p>
          )}
          <div className="mt-5 flex justify-end gap-2">
            <button type="button" className="pill" onClick={onClose}>
              {t("done")}
            </button>
            <button
              type="button"
              className="primary-btn"
              onClick={() => {
                onWarnings(new Set());
                onTint();
                setHeard(undefined);
                setWarnings(new Map());
                setProgress(0);
                setError(undefined);
                setPhase("choose");
                if (!sdk) import("@tilawa/core/web").then(setSdk, () => setError("loadError"));
              }}
            >
              {t("retry")}
            </button>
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

  return (
    <div className="flex w-full items-center justify-between gap-2">
      <span role="status">
        {phase === "listening"
          ? heard
            ? t("at", { ayah: formatNumber(heard.ayah) })
            : t("listening")
          : phase === "finishing"
            ? t("finishing")
            : progress > 0 && progress < 100
              ? t("loading", { percent: formatNumber(progress) })
              : t("preparing")}
      </span>
      {phase === "listening" ? (
        <button
          type="button"
          className="primary-btn shrink-0"
          onClick={() => {
            setPhase("finishing");
            void take.current?.stop();
          }}
        >
          <Square size={16} aria-hidden />
          {t("stop")}
        </button>
      ) : (
        <button type="button" className="pill" onClick={onClose}>
          {t("cancel")}
        </button>
      )}
    </div>
  );
}
