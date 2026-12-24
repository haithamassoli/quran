/**
 * «وضع الاستماع», ported from the native screen (`listening/ListeningScreen.kt` and its siblings). From the top:
 * «رجوع», the surah's artwork in a cookie shape, «سورة الكهف» over «الجزء ١٥ · مكية · ١١٠ آيات» and «قائمة
 * السور»; the ayah on its stage; the reciter card; the ayah slider with «الآية ١٠» and «من ١١٠» under it; previous,
 * play and next; «عشوائي», «مؤقّت النوم», «التنزيلات» and «الخلفية»; the surah dial.
 *
 * The window's shape only moves the pieces (listening.css, as native `ListeningArrangement.kt`): one column on a
 * phone, the ayah beside the controls on a phone on its side (without the dial), and on a tablet on its side or a
 * desktop the ayah filling the left half and the header and controls the right one.
 *
 * The surah's palette (palettes.ts) colours the artwork, the play button, the part of the slider already heard and
 * the «ألوان السورة» background, and moves into the next surah's colours with the recitation.
 *
 * Left alone while the voice is heard, the header and the controls fade away and the ayah moves to the middle of
 * the screen over the scene, which moves slowly behind it (rest.ts, sky.tsx).
 *
 * Its [player] belongs to the reader, so the recitation goes on when this screen closes and the reader shows it in
 * its dock. The screen shows the recitation in the system's media controls while it is open (media.ts).
 */

import { Slider, SliderControl, SliderThumb, SliderTrack } from "@ui-sdk/react/slider";
import {
  ArrowLeft,
  AudioLines,
  ChevronDown,
  Download,
  LoaderCircle,
  MoonStar,
  Palette,
  Pause,
  Play,
  Shuffle,
  SkipBack,
  SkipForward,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { type CSSProperties, useEffect, useRef, useState, useSyncExternalStore } from "react";
import { IndexIcon } from "@/components/index-icon";
import { formatNumber } from "@/lib/format";
import { readData } from "../data";
import { afterRelease, primaryPress } from "../pointers";
import { Sheet, SheetLook } from "../sheet";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { SurahArtwork } from "./artwork";
import { Dial } from "./dial";
import { Downloads } from "./downloads";
import { juzOf } from "./labels";
import { paletteStyle } from "./palettes";
import type { Player } from "./player";
import { ReciterSheet } from "./reciter-sheet";
import { findReciter } from "./reciters";
import { useRest, useWayToMiddle } from "./rest";
import { ShuffleSheet, shuffleNames } from "./shuffle";
import { Backdrop, type Scene, savedScene, saveScene, scenes, useSky } from "./sky";
import { SurahList } from "./surah-list";
import { TimerSheet, useTimerLabel } from "./timer";
import "./listening.css";

type Panel = "surahs" | "reciter" | "shuffle" | "timer" | "downloads" | "background";
type State = ReturnType<Player["snapshot"]>;

/** Ayahs this long or longer take the medium and the small size, and drop the neighbours around them. */
const mediumAyah = 80;
const longAyah = 160;

/** The text of every ayah, keyed `surah * 1000 + ayah`, from the reader's lookup (cached for offline use). */
function useVerses(page: ReaderPage) {
  const [index, set] = useState<Map<number, string>>();
  const [failed, fail] = useState(false);
  useEffect(() => {
    if (failed || index) return;
    const controller = new AbortController();
    readData<Ayah[]>("lookup", controller.signal).then(
      (rows) => {
        if (!controller.signal.aborted) set(new Map(rows.map((row) => [row.key, row.text])));
      },
      () => {
        if (!controller.signal.aborted) fail(true);
      },
    );
    return () => controller.abort();
  }, [failed, index]);
  return {
    text: (key: number) => index?.get(key) ?? page.ayahs.find((row) => row.key === key)?.text,
    settled: failed || index !== undefined,
    retry: () => {
      fail(false);
      set(undefined);
    },
  };
}

/**
 * The ayah on its stage, with the ones before and after it faint around it when there is room. A new ayah arrives
 * from the side the recitation moves to. The stage ends where the header and the controls begin: the ayah scrolls
 * inside it and fades at its edges instead of drawing over them.
 */
function Stage({ page, state }: { page: ReaderPage; state: State }) {
  const t = useTranslations("ListeningUi");
  const r = useTranslations("Reader");
  const verses = useVerses(page);
  const key = state.surah * 1000 + state.ayah;
  const [seen, setSeen] = useState({ key, direction: 1 });
  if (seen.key !== key) setSeen({ key, direction: key > seen.key ? 1 : -1 });
  const text = verses.text(key);
  const length = text
    ? text.length >= longAyah
      ? "long"
      : text.length >= mediumAyah
        ? "medium"
        : "short"
    : undefined;
  const lit = state.phase === "playing";
  const stage = useRef<HTMLDivElement>(null);
  useWayToMiddle(stage);
  return (
    <div ref={stage} className="listen-stage" data-length={length}>
      <div
        className="listen-ayah"
        key={key}
        data-lit={lit}
        style={{ "--from": seen.direction } as CSSProperties}
      >
        <p className="listen-neighbour quran-font" aria-hidden="true">
          {verses.text(key - 1)}
        </p>
        {text ? (
          <p className="listen-verse quran-font" aria-live="polite">
            {text}
            {"\u00a0"}
            {formatNumber(state.ayah)}
          </p>
        ) : verses.settled ? (
          <button type="button" className="listen-retry" onClick={verses.retry}>
            {t("unavailable")} · {r("retry")}
          </button>
        ) : (
          <LoaderCircle className="m-auto animate-spin" aria-label={r("loading")} />
        )}
        <p className="listen-neighbour quran-font" aria-hidden="true">
          {verses.text(key + 1)}
        </p>
      </div>
    </div>
  );
}

/** Who recites and how fast, as one button: both choices are in the sheet it opens. */
function ReciterCard({ state, onOpen }: { state: State; onOpen: () => void }) {
  const t = useTranslations("ListeningUi");
  const reciter = findReciter(state.reader);
  const name = reciter?.name ?? "";
  const speed = t("speed", { value: formatNumber(state.speed) });
  return (
    <button
      type="button"
      className="listen-card"
      aria-label={t("reciterCard", { name, speed })}
      onClick={onOpen}
    >
      <span className="listen-voice" aria-hidden="true">
        <AudioLines />
      </span>
      <span className="min-w-0 flex-1 text-start" aria-hidden="true">
        {/* The tag shares the line of the label: beside the name it would cut a long one short. */}
        <span className="flex items-center gap-2 text-xs">
          <span className="opacity-90">{t("reciter")}</span>
          {reciter?.recording && <span className="recording-tag">{reciter.recording}</span>}
        </span>
        <span className="block truncate font-semibold text-base">{reciter?.person}</span>
      </span>
      <span
        className="listen-speed"
        data-golden={state.speed !== 1 || undefined}
        aria-hidden="true"
      >
        {speed}
      </span>
      <ChevronDown className="size-5 shrink-0" aria-hidden="true" />
    </button>
  );
}

/**
 * A drag previews the destination; only letting go moves the recitation. The part already heard waves while the
 * voice is heard and lies flat while paused or with reduced motion (listening.css). A `Slider` of @ui-sdk/react: the
 * arrows step an ayah, Page Up and Page Down ten, Home and End go to the first and the last.
 */
function AyahSlider({ state, count, player }: { state: State; count: number; player: Player }) {
  const t = useTranslations("ListeningUi");
  const l = useTranslations("Listening");
  const [preview, seek] = useState<number>();
  const value = preview ?? state.ayah;
  const fraction = count > 1 ? (value - 1) / (count - 1) : 0;
  const go = (target: number) => {
    if (target !== state.ayah) player.skip(target - state.ayah);
    seek(undefined);
  };
  return (
    <div className="listen-slider">
      <Slider
        className="listen-track"
        style={{ "--fraction": fraction } as CSSProperties}
        data-waving={(state.phase === "playing" && preview === undefined) || undefined}
        thumbAlignment="edge"
        min={1}
        max={count}
        value={value}
        format={(ayah) => l("position", { ayah: formatNumber(ayah), count: formatNumber(count) })}
        onValueChange={seek}
        onValueCommit={go}
        // The slider reports no commit for a move back to where it started, nor for Escape: the preview ends with
        // the pointer, the key or the focus all the same. After the slider has heard them: it ends a drag with
        // the move it was holding, and Escape puts its value back as a change, past which the key goes no further.
        onPointerDownCapture={(e) => {
          if (primaryPress(e.nativeEvent)) afterRelease(e.nativeEvent, () => seek(undefined));
        }}
        onKeyDownCapture={(e) => {
          if (e.key === "Escape") setTimeout(() => seek(undefined));
        }}
        onBlur={(e) => {
          if (!e.currentTarget.contains(e.relatedTarget)) seek(undefined);
        }}
      >
        <SliderControl className="listen-control">
          <SliderTrack className="listen-rail">
            <span className="listen-heard" aria-hidden="true" />
            <span className="listen-unheard" aria-hidden="true" />
            <SliderThumb className="listen-knob" aria-label={l("seek")} />
          </SliderTrack>
        </SliderControl>
      </Slider>
      {/* The slider says both numbers already. */}
      <div className="listen-pills" aria-hidden="true">
        <span className="heard">{t("ayah", { ayah: formatNumber(value) })}</span>
        <span>{t("of", { count: formatNumber(count) })}</span>
      </div>
    </div>
  );
}

/** The recitation is what this screen is for: its button is the largest, and squarer while it plays. */
function Transport({ state, count, player }: { state: State; count: number; player: Player }) {
  const t = useTranslations("ListeningUi");
  const l = useTranslations("Listening");
  const { phase } = state;
  const active = phase === "playing" || phase === "loading";
  return (
    <div className="listen-transport">
      <button
        type="button"
        className="listen-step"
        disabled={state.ayah <= 1}
        aria-label={l("previous")}
        title={l("previous")}
        onClick={() => player.skip(-1)}
      >
        <SkipBack className="rtl:rotate-180" fill="currentColor" />
      </button>
      <button
        type="button"
        className="listen-play"
        data-active={active || undefined}
        aria-label={active ? l("pause") : phase === "error" ? t("retry") : l("play")}
        title={active ? l("pause") : phase === "error" ? t("retry") : l("play")}
        onClick={active ? player.pause : player.play}
      >
        {phase === "loading" && <span className="listen-loading" aria-hidden="true" />}
        {active ? <Pause fill="currentColor" /> : <Play fill="currentColor" />}
      </button>
      <button
        type="button"
        className="listen-step"
        disabled={state.ayah >= count}
        aria-label={l("next")}
        title={l("next")}
        onClick={() => player.skip(1)}
      >
        <SkipForward className="rtl:rotate-180" fill="currentColor" />
      </button>
    </div>
  );
}

/**
 * What the recitation is set to, each named under its icon. A tile turns golden while its setting is at work, and
 * its words change with it, so the colour is never the only sign.
 */
function SceneActions({ state, open }: { state: State; open: (panel: Panel) => void }) {
  const t = useTranslations("ListeningUi");
  const timer = useTimerLabel(state.timer);
  return (
    <div className="listen-tiles">
      <button
        type="button"
        data-active={state.shuffle !== "off" || undefined}
        onClick={() => open("shuffle")}
      >
        <Shuffle className="rtl:rotate-180" aria-hidden="true" />
        {state.shuffle === "off" ? t("shuffle") : t(shuffleNames[state.shuffle])}
      </button>
      <button
        type="button"
        data-active={state.timer !== "off" || undefined}
        aria-label={timer.spoken}
        onClick={() => open("timer")}
      >
        <MoonStar aria-hidden="true" />
        <span aria-hidden="true">{timer.shown}</span>
      </button>
      <button type="button" onClick={() => open("downloads")}>
        <Download aria-hidden="true" />
        {t("downloads")}
      </button>
      <button type="button" onClick={() => open("background")}>
        <Palette aria-hidden="true" />
        {t("background")}
      </button>
    </div>
  );
}

/** «خلفية الاستماع»: the four scenes, each with a thumbnail of itself in the colours it would have now. */
function BackgroundSheet({
  scene,
  phase,
  surah,
  choose,
  onClose,
}: {
  scene: Scene;
  phase: number;
  surah: number;
  choose: (scene: Scene) => void;
  onClose: () => void;
}) {
  const t = useTranslations("ListeningUi");
  return (
    <Sheet title={t("backgroundTitle")} onClose={onClose}>
      <div className="flex flex-col gap-3 p-4">
        <p className="text-sm">{t("backgroundDetail")}</p>
        <div className="listen-options">
          {scenes.map((id) => (
            <button
              key={id}
              type="button"
              aria-pressed={scene === id}
              className="listen-option display-row"
              onClick={() => {
                choose(id);
                onClose();
              }}
            >
              <Backdrop
                scene={id}
                phase={phase}
                className="listen-thumb"
                style={paletteStyle(surah)}
              />
              <span className="flex-1 text-start">{t(id)}</span>
              <span className="listen-radio" aria-hidden="true" />
            </button>
          ))}
        </div>
      </div>
    </Sheet>
  );
}

export function Listening({
  catalog,
  page,
  player,
  onExit,
}: {
  catalog: Catalog;
  page: ReaderPage;
  player: Player;
  onExit: () => void;
}) {
  const t = useTranslations("ListeningUi");
  const l = useTranslations("Listening");
  const surahText = useTranslations("Surah");
  const state = useSyncExternalStore(player.subscribe, player.snapshot);
  const [panel, show] = useState<Panel>();
  const [scene, setScene] = useState<Scene>(savedScene);
  const phase = useSky();
  const screen = useRef<HTMLDivElement>(null);
  const heard = state.phase === "playing" || state.phase === "loading";
  const resting = useRest(heard && !panel, screen);
  const { surah, ayah } = state;
  const info = catalog.surahs[surah - 1];
  const count = info?.count ?? 1;
  const juz = juzOf(catalog, surah, ayah);
  const details = [
    juz && t("juz", { juz: formatNumber(juz) }),
    surahText(info?.place ? "revelation.madinah" : "revelation.makkah"),
    surahText("ayahs", { count, formatted: formatNumber(count) }),
  ].filter(Boolean);
  const close = () => show(undefined);
  return (
    <div
      ref={screen}
      className="reader listening"
      data-scene={scene}
      data-resting={resting || undefined}
      data-playing={state.phase === "playing"}
      style={paletteStyle(surah)}
    >
      <Backdrop scene={scene} phase={phase} className="listen-screen-backdrop" />
      <header className="listen-header">
        <button
          type="button"
          className="listen-round"
          aria-label={t("back")}
          title={t("back")}
          onClick={onExit}
        >
          <ArrowLeft className="rtl:rotate-180" />
        </button>
        <SurahArtwork key={surah} catalog={catalog} surah={surah} className="listen-artwork" />
        <div className="flex min-w-0 flex-1 flex-col">
          <h1 className="truncate">{l("surah", { name: info?.name ?? "" })}</h1>
          <p className="truncate">{details.join(" · ")}</p>
        </div>
        <button
          type="button"
          className="listen-round"
          aria-label={t("surahs")}
          title={t("surahs")}
          onClick={() => show("surahs")}
        >
          <IndexIcon />
        </button>
      </header>
      <Stage page={page} state={state} />
      <div className="listen-controls">
        {state.phase === "error" && (
          <div className="listen-error" role="alert">
            <button type="button" onClick={player.play}>
              {t("audioFailed")}
            </button>
          </div>
        )}
        <ReciterCard state={state} onOpen={() => show("reciter")} />
        <AyahSlider key={surah} state={state} count={count} player={player} />
        <Transport state={state} count={count} player={player} />
        <SceneActions state={state} open={show} />
        <Dial catalog={catalog} current={surah} tune={(n) => player.tune(n)} />
      </div>
      {/* The sheets wear the scene's colours, as the native ListeningSheetTheme.kt. */}
      <SheetLook value={{ className: "listening-sheet", style: paletteStyle(surah) }}>
        {panel === "surahs" && (
          <SurahList
            catalog={catalog}
            player={player}
            onClose={close}
            onChoose={(n) => {
              // The surah being heard goes on as it is instead of starting its ayah over.
              if (n !== surah || state.phase !== "playing") player.tune(n);
              close();
            }}
          />
        )}
        {panel === "reciter" && <ReciterSheet player={player} onClose={close} />}
        {panel === "shuffle" && <ShuffleSheet player={player} onClose={close} />}
        {panel === "timer" && <TimerSheet player={player} catalog={catalog} onClose={close} />}
        {panel === "downloads" && (
          <Downloads reader={state.reader} catalog={catalog} onClose={close} />
        )}
        {panel === "background" && (
          <BackgroundSheet
            scene={scene}
            phase={phase}
            surah={surah}
            onClose={close}
            choose={(id) => {
              setScene(id);
              saveScene(id);
            }}
          />
        )}
      </SheetLook>
    </div>
  );
}
