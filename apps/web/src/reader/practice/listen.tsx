import type { MemorizationPassage } from "@tilawa/core";
import { Pause, Play } from "lucide-react";
import { useTranslations } from "next-intl";
import { useCallback, useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { type AyahSpan, recitationUrl, repeatStep, surahAudioUrl } from "@/lib/quran";
import {
  downloadComplete,
  hasDownload,
  reciterKind,
  savedClip,
  savedSurahFile,
  seekTo,
  surahTiming,
} from "../listening/audio";
import { isComplete, listReciters } from "../listening/reciters";
import { reference } from "../navigation/common";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { passages } from "./exercise";
import { NumberField } from "./fields";

type Phase = "edit" | "playing" | "gap" | "paused" | "error" | "done";

/** The surah file in the element, for a reciter with one file per surah; `local` is a downloaded copy's blob URL. */
interface Loaded {
  reader: string;
  surah: number;
  url: string;
  local?: string;
}

/**
 * Where one ayah is heard for a reciter with one file per surah: its stretch of the surah file, downloaded or
 * streamed, as the listening player plays it. The file stays loaded while the passage repeats within it.
 */
async function surahSource(
  reader: string,
  surah: number,
  ayah: number,
  count: number,
  loaded: Loaded | undefined,
  signal: AbortSignal,
): Promise<{ file: Loaded; span?: AyahSpan }> {
  const spans = await surahTiming(reader, surah, count, signal);
  const span = spans[ayah - 1];
  if (loaded?.reader === reader && loaded.surah === surah) return { file: loaded, span };
  const saved = await savedSurahFile(reader, surah);
  const local = saved && URL.createObjectURL(saved);
  const url = local ?? surahAudioUrl(reader, surah);
  if (!url) throw new Error("No surah file");
  return { file: { reader, surah, url, local }, span };
}

export function Listen({
  catalog,
  page,
  rows,
  passage,
  recite,
}: {
  catalog: Catalog;
  page: ReaderPage;
  rows: Ayah[];
  /** What to repeat, when it is not the first passage of the page: today's lesson. */
  passage?: MemorizationPassage;
  recite: (range: MemorizationPassage) => void;
}) {
  const t = useTranslations("Training");
  const [range, setRange] = useState(
    () => passage ?? passages(page.words)[0] ?? { surah: 1, fromAyah: 1, toAyah: 1 },
  );
  const { surah, fromAyah, toAyah } = range;
  const [reader, setReader] = useState("husary");
  const [each, setEach] = useState(3);
  const [rounds, setRounds] = useState(1);
  const [gap, setGap] = useState(2);
  const [progressive, setProgressive] = useState(true);
  const [index, setIndex] = useState(0);
  const [phase, setPhase] = useState<Phase>("edit");
  const audio = useRef<HTMLAudioElement | undefined>(undefined);
  const timer = useRef(0);
  const loaded = useRef<Loaded | undefined>(undefined);
  /** The blob URL of a downloaded ayah clip in the element, released when another replaces it. */
  const clip = useRef<string | undefined>(undefined);
  const loading = useRef<AbortController | undefined>(undefined);
  // What the device keeps of the chosen reciter. «ابدأ الاستماع» waits for it (a moment): a voice with nothing kept
  // streams within the click, as Safari requires, and only a kept one waits for the device, so a quick start never
  // streams a kept voice offline nor starts a streamed one too late for Safari. A device that cannot tell keeps
  // nothing. Only a complete download listens without the network.
  const [kept, setKept] = useState<{ reader: string; any: boolean; complete: boolean }>();
  useEffect(() => {
    let current = true;
    void Promise.all([hasDownload(reader), downloadComplete(reader, catalog)])
      .catch(() => [false, false] as const)
      .then(([any, complete]) => {
        if (current) setKept({ reader, any, complete });
      });
    return () => {
      current = false;
    };
  }, [reader, catalog]);
  const device = kept?.reader === reader ? kept : undefined;
  const release = useCallback(() => {
    if (clip.current) URL.revokeObjectURL(clip.current);
    clip.current = undefined;
  }, []);

  const stop = useCallback(() => {
    clearTimeout(timer.current);
    loading.current?.abort();
    const element = audio.current;
    if (loaded.current?.local) URL.revokeObjectURL(loaded.current.local);
    loaded.current = undefined;
    release();
    if (!element) return;
    audio.current = undefined;
    element.onended = element.onerror = element.ontimeupdate = null;
    element.pause();
    element.removeAttribute("src");
    element.load();
  }, [release]);
  useEffect(() => {
    const interrupt = () => {
      if (document.hidden && audio.current) {
        stop();
        setPhase("paused");
      }
    };
    document.addEventListener("visibilitychange", interrupt);
    return () => {
      document.removeEventListener("visibilitychange", interrupt);
      stop();
    };
  }, [stop]);
  const step = (i: number) => repeatStep(fromAyah, toAyah, each, rounds, i);
  // Reuse the element authorised by the initial click, including after a silent gap on Safari.
  function play(i: number) {
    const item = step(i);
    if (!item) {
      stop();
      setPhase("done");
      return;
    }
    const element = audio.current ?? new Audio();
    audio.current = element;
    setIndex(i);
    setPhase("playing");
    const fail = () => {
      if (audio.current === element) {
        stop();
        setPhase("error");
      }
    };
    const finished = () => {
      element.onended = element.ontimeupdate = null;
      if (gap) {
        setPhase("gap");
        timer.current = window.setTimeout(() => play(i + 1), gap * 1000);
      } else play(i + 1);
    };
    element.onerror = fail;
    element.onended = finished;
    loading.current?.abort();
    if (reciterKind(reader) !== "surah") {
      element.ontimeupdate = null;
      const url = recitationUrl(reader, surah, item.ayah);
      if (!device?.any) {
        // At once, still within the click that started it: Safari refuses a later start.
        release();
        element.src = url;
        void element.play().catch(fail);
        return;
      }
      // A downloaded voice plays from the device, offline too, as the listening player plays it; an ayah missing
      // from a partial download streams.
      const controller = new AbortController();
      loading.current = controller;
      savedClip(reader, url).then(
        (saved) => {
          if (controller.signal.aborted || audio.current !== element) return;
          release();
          if (saved) clip.current = URL.createObjectURL(saved);
          element.src = clip.current ?? url;
          void element.play().catch(fail);
        },
        () => {
          if (!controller.signal.aborted) fail();
        },
      );
      return;
    }
    release();
    const controller = new AbortController();
    loading.current = controller;
    const count = catalog.surahs[surah - 1]?.count ?? 0;
    surahSource(reader, surah, item.ayah, count, loaded.current, controller.signal).then(
      ({ file, span }) => {
        if (controller.signal.aborted || audio.current !== element) {
          // Stopped while the file was read: a copy made for this start is nobody's.
          if (file !== loaded.current && file.local) URL.revokeObjectURL(file.local);
          return;
        }
        if (file !== loaded.current) {
          if (loaded.current?.local) URL.revokeObjectURL(loaded.current.local);
          loaded.current = file;
          element.src = file.url;
        }
        if (span) {
          // The ayah's stretch of the surah file ends where the next ayah starts.
          element.ontimeupdate = () => {
            if (span.end !== null && element.currentTime * 1000 >= span.end) {
              element.pause();
              finished();
            }
          };
        }
        const start = span ? seekTo(element, span.start / 1000, controller.signal) : undefined;
        void Promise.resolve(start)
          .then(() => element.play())
          .catch(() => {
            if (!controller.signal.aborted) fail();
          });
      },
      () => {
        if (!controller.signal.aborted) fail();
      },
    );
  }
  const item = step(index);
  if (phase === "done")
    return (
      <div className="space-y-3">
        <p>{t("finished")}</p>
        <button className="primary-btn w-full" type="button" onClick={() => recite(range)}>
          {t("recite")}
        </button>
        <button className="pill w-full" type="button" onClick={() => setPhase("edit")}>
          {t("editClip")}
        </button>
      </div>
    );
  if (phase !== "edit" && item) {
    const key = surah * 1000 + item.ayah;
    const words = rows.find((row) => row.key === key)?.text.split(" ") ?? [];
    const count = progressive ? Math.ceil(words.length * item.visibleFraction) : words.length;
    return (
      <div className="space-y-4">
        <p className="text-primary" aria-live="polite">
          {reference(catalog, key)} ·{" "}
          {t("cycle", {
            repeat: formatNumber(item.repetition),
            each: formatNumber(each),
            round: formatNumber(item.round),
            rounds: formatNumber(rounds),
          })}
        </p>
        <div className="max-h-[38dvh] overflow-y-auto rounded-2xl bg-card p-4">
          <p className="quran-font text-2xl leading-[2]">
            {words.slice(0, count).map((word, i) => (
              // biome-ignore lint/suspicious/noArrayIndexKey: the words of an ayah never move, and they repeat
              <span className="appears" key={`${key}-${i}`}>
                {i > 0 && " "}
                {word}
              </span>
            ))}
            {count < words.length && " …"}
          </p>
        </div>
        {phase === "error" && <p role="alert">{t("audioError")}</p>}
        {phase === "gap" && <p role="status">{t("yourTurn")}</p>}
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            className="primary-btn"
            onClick={() => {
              if (phase === "paused" || phase === "error") play(index);
              else {
                stop();
                setPhase("paused");
              }
            }}
          >
            {phase === "paused" || phase === "error" ? (
              <>
                <Play />
                {t("playAgain")}
              </>
            ) : (
              <>
                <Pause />
                {t("pause")}
              </>
            )}
          </button>
          <button
            type="button"
            className="pill"
            onClick={() => {
              stop();
              setPhase("edit");
            }}
          >
            {t("editClip")}
          </button>
        </div>
      </div>
    );
  }
  return (
    <div className="space-y-3">
      <label className="flex items-center justify-between">
        {t("reader")}
        <select className="pill bg-card" value={reader} onChange={(e) => setReader(e.target.value)}>
          {listReciters()
            .filter(isComplete)
            .map(({ id, name }) => (
              <option key={id} value={id}>
                {name}
              </option>
            ))}
        </select>
      </label>
      <label className="flex items-center justify-between">
        {t("surah")}
        <select
          className="pill bg-card"
          value={surah}
          onChange={(e) => {
            const n = Number(e.target.value);
            setRange({
              surah: n,
              fromAyah: 1,
              toAyah: Math.min(5, catalog.surahs[n - 1]?.count ?? 1),
            });
          }}
        >
          {catalog.surahs.map((s) => (
            <option key={s.surah} value={s.surah}>
              {s.name}
            </option>
          ))}
        </select>
      </label>
      <div className="flex flex-wrap justify-between gap-2">
        <NumberField
          label={t("from")}
          value={fromAyah}
          max={catalog.surahs[surah - 1]?.count ?? 1}
          onChange={(n) => setRange({ ...range, fromAyah: n, toAyah: Math.max(toAyah, n) })}
        />
        <NumberField
          label={t("to")}
          value={toAyah}
          min={fromAyah}
          max={catalog.surahs[surah - 1]?.count ?? 1}
          onChange={(n) => setRange({ ...range, toAyah: n })}
        />
      </div>
      <div className="space-y-3 border-t pt-3">
        <NumberField label={t("each")} value={each} max={10} onChange={setEach} />
        <NumberField label={t("rounds")} value={rounds} max={10} onChange={setRounds} />
        <NumberField label={t("gap")} value={gap} min={0} max={10} onChange={setGap} />
      </div>
      <label className="flex min-h-11 cursor-pointer items-center justify-between">
        {t("hide")}
        <input
          type="checkbox"
          className="size-5 accent-primary"
          checked={progressive}
          onChange={(e) => setProgressive(e.target.checked)}
        />
      </label>
      {!device?.complete && <p className="text-sm text-muted-foreground">{t("online")}</p>}
      <button
        type="button"
        className="primary-btn w-full"
        disabled={!device}
        onClick={() => play(0)}
      >
        <Play />
        {t("play")}
      </button>
    </div>
  );
}
