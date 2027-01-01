/** Free recitation shares the microphone and model with memorization. Only the current position lives here. */
import type { PositionEvent } from "@tilawa/core";
import { Mic, X } from "lucide-react";
import { useCallback, useEffect, useEffectEvent, useMemo, useRef, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { useAwake } from "./awake";
import { loadTake } from "./features";
import { pageOf } from "./page-of";
import { loadedPage, loadPage } from "./pages";
import type { Failure, startTake } from "./practice/reciter";
import { recall, remember } from "./settings";
import { Sheet } from "./sheet";
import { split } from "./split";
import type { Catalog, ReaderPage } from "./types";
import { pageAfter, voiceMark, wordPage } from "./voice-position";

const introduced = "reader-voice-introduced";
export const usedVoice = () => !!recall(introduced);

/** What listens to the reader, 300 kB without its model: loaded with the intro, or ahead for a later visit (preload.ts). */
export const voiceEngine = split(() =>
  Promise.all([import("@tilawa/core/web"), loadTake()]).then(([sdk, startTake]) => ({
    sdk,
    startTake,
  })),
);

/**
 * The vertical view keeps the pages around the centred one mounted, and `page` is only the centred one: a word drawn
 * inside the window needs no turn, which would snap the scroller back to the top of its page.
 */
function inWindow(key: number) {
  const box = document.querySelector(`[data-word="${key}"]`)?.getBoundingClientRect();
  return !!box && box.bottom > 0 && box.top < innerHeight && box.right > 0 && box.left < innerWidth;
}

interface Session {
  listening?: boolean;
  progress?: number;
  error?: Failure;
  position?: PositionEvent;
}

export function useVoiceFollow({
  catalog,
  page,
  facing,
  onStart,
  onTurn,
  intro,
  openIntro,
  close,
}: {
  catalog: Catalog;
  page: ReaderPage;
  facing?: number;
  onStart: () => void;
  onTurn: (page: number, signal: AbortSignal) => void;
  intro: boolean;
  openIntro: () => void;
  close: () => void;
}) {
  const t = useFirstTranslations("VoiceFollow");
  const r = useFirstTranslations("Reader");
  const p = useFirstTranslations("Practice");
  const [known, setKnown] = useState(usedVoice);
  // For the intro alone: elsewhere it is looked for at the tap (`entry`).
  const [engine, setEngine] = useState(voiceEngine.current);
  const [failed, fail] = useState(false);
  const [session, set] = useState<Session>();
  const take = useRef<ReturnType<typeof startTake> | undefined>(undefined);
  const meter = useRef<HTMLSpanElement>(null);

  // «بدء التتبّع» waits for the engine, so that the tap itself finds it. Neither the model nor the mic is opened here.
  useEffect(() => {
    if (!intro || engine || failed) return;
    let current = true;
    voiceEngine.ask().then(
      () => current && setEngine(voiceEngine.current),
      () => current && fail(true),
    );
    return () => {
      current = false;
    };
  }, [intro, engine, failed]);

  const end = useCallback(() => {
    take.current?.cancel();
    take.current = undefined;
    set(undefined);
  }, []);
  useEffect(() => {
    const interrupt = () => {
      if (document.hidden) end();
    };
    document.addEventListener("visibilitychange", interrupt);
    return () => {
      document.removeEventListener("visibilitychange", interrupt);
      take.current?.cancel();
    };
  }, [end]);
  useAwake(!!session && !session.error);

  function start() {
    const engine = voiceEngine.current();
    if (!engine) return;
    if (intro) close();
    setKnown(true);
    remember(introduced, "1");
    onStart();
    set({});
    take.current = engine.startTake(
      engine.sdk,
      {},
      {
        progress: (progress) => set({ progress }),
        listening: () => set((current) => ({ ...current, listening: true })),
        event: (event) => {
          if (event.type === "position") set({ listening: true, position: event });
        },
        // The raw signal arrives about 50 times a second. Only the meter needs those updates.
        level: (db) => {
          if (meter.current)
            meter.current.style.scale = `1 ${Math.max(0, Math.min(1, (db + 60) / 50))}`;
        },
        failed: (error) => set({ error }),
      },
    );
  }

  const position = session?.position;
  const visible = (key: number) =>
    page.words.some((w) => w.key === key) ||
    !!(facing && loadedPage(facing)?.words.some((w) => w.key === key));
  const found = position && voiceMark(position, visible);
  const marked = found?.key;
  const locked = found?.locked ? marked : undefined;
  // One object for as long as the mark stays where it is: this runs with everything that changes in the reader, and a
  // page that is given another object is built again (mushaf.tsx).
  const mark = useMemo(
    () => (marked ? { key: marked, locked: locked !== undefined } : undefined),
    [marked, locked],
  );
  // A manual turn or scroll is left alone until the next distinct word. A new word, a lost lock or cancellation
  // also invalidates an outstanding lookup or page load before it can move the reader. The last printed word of a
  // page opens the next one (pageAfter), unless it is already open: the other page of the pair, or the centred one of
  // the vertical view. A page on screen tells its own last word at once, without awaiting, so a turn by hand meanwhile
  // is never undone.
  const follow = useEffectEvent(async (key: number, signal: AbortSignal) => {
    const drawn = Number(
      document
        .querySelector(`[data-word="${key}"]`)
        ?.closest("[data-page]")
        ?.getAttribute("data-page"),
    );
    const here = [
      page,
      facing ? loadedPage(facing) : undefined,
      drawn ? loadedPage(drawn) : undefined,
    ].find((p) => p?.words.some((w) => w.key === key));
    if (here) {
      const shown = pageAfter(key, here);
      const open =
        shown === here.page
          ? visible(key) || inWindow(key)
          : shown === page.page || shown === facing;
      if (!open) onTurn(shown, signal);
      return;
    }
    if (inWindow(key)) return;
    const start = await pageOf(catalog, Math.floor(key / 1_000_000), Math.floor(key / 1000) % 1000);
    if (!start || signal.aborted) return;
    const number = await wordPage(key, start, loadPage);
    if (!number || signal.aborted) return;
    const shown = pageAfter(key, await loadPage(number));
    if (!signal.aborted) onTurn(shown, signal);
  });
  useEffect(() => {
    if (!locked) return;
    const controller = new AbortController();
    // A page unavailable offline leaves the reader in place. The next word tries again.
    void follow(locked, controller.signal).catch(() => {});
    return () => controller.abort();
  }, [locked]);

  const heard = position?.observed[0]?.word;
  function status() {
    if (session?.error) return p(session.error);
    if (locked && heard)
      return t("locked", {
        surah: catalog.surahs[heard.surah - 1]?.name ?? formatNumber(heard.surah),
        ayah: formatNumber(heard.ayah),
      });
    if (position?.state === "ambiguous" || position?.state === "lost") return t("uncertain");
    if (session?.listening) return p("listening");
    if (session?.progress && session.progress < 100)
      return p("loading", { percent: formatNumber(session.progress) });
    return t("preparing");
  }

  return {
    mark,
    end,
    /** Starts at once for a reader who has used it. Until the engine is there it opens the intro, which waits for it. */
    entry: () => (known && voiceEngine.current() ? start() : openIntro()),
    dialog: intro && (
      <Sheet title={r("voiceFollow")} onClose={close}>
        <div className="space-y-4 p-5">
          <p>{t("intro")}</p>
          <p className="text-sm text-muted-foreground">{p("privacy")}</p>
          {failed && <p role="alert">{p("loadError")}</p>}
          <div className="flex justify-end gap-2">
            <button type="button" className="pill" onClick={close}>
              {p("cancel")}
            </button>
            {failed ? (
              <button type="button" className="primary-btn" onClick={() => fail(false)}>
                {r("retry")}
              </button>
            ) : (
              <button type="button" className="primary-btn" disabled={!engine} onClick={start}>
                <Mic size={18} aria-hidden />
                {t("start")}
              </button>
            )}
          </div>
        </div>
      </Sheet>
    ),
    bar: session && (
      <div className="flex items-center gap-2 pe-3 py-1">
        <button
          type="button"
          className="icon-btn"
          aria-label={t("end")}
          title={t("end")}
          onClick={end}
        >
          <X aria-hidden />
        </button>
        {!session.error && (
          <span
            className="relative grid size-9 shrink-0 place-items-center overflow-hidden rounded-full bg-primary/10 text-primary"
            aria-hidden
          >
            <span ref={meter} className="absolute inset-0 origin-bottom scale-y-0 bg-primary/25" />
            <Mic size={19} />
          </span>
        )}
        <span role="status" aria-live="polite" className="flex-1">
          {status()}
        </span>
        {session.error && (
          <button type="button" className="primary-btn shrink-0" onClick={start}>
            {r("retry")}
          </button>
        )}
      </div>
    ),
  };
}
