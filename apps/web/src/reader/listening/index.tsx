/**
 * «وضع الاستماع», ported from the native screen (`listening/ListeningScreen.kt` and its siblings). From the top:
 * «رجوع», «سورة الكهف» over «الجزء ١٥ · مكية · ١١٠ آيات», «الإذاعة» (../radio) and «قائمة
 * السور»; the ayahs, which the reader scrolls and presses (ayah.tsx); the reciter card; the ayah slider with «الآية ١٠» and «من ١١٠» under it; previous,
 * play and next; «تكرار», «عشوائي», «مؤقّت النوم», «التنزيلات» and «الخلفية»; the surah dial.
 *
 * While a selected recitation is heard the header says so («تلاوة مختارة · الآيات ١٦–٣٦»), the slider and the steps go
 * by its marks, its neighbours take the place of the dial (excerpts.tsx), and «عشوائي» and «التنزيلات», which it does
 * not have, are gone, and so is «تكرار».
 *
 * «تكرار» opens no sheet: the slider's place becomes the picker of the passage (repeat-picker.tsx), under the ayah.
 *
 * The window's shape only moves the pieces (listening.css, as native `ListeningArrangement.kt`): one column on a
 * phone, the ayah beside the controls on a phone on its side (without the dial), and on a tablet on its side or a
 * desktop the ayah filling the left half and the header and controls the right one.
 *
 * The surah's palette (palettes.ts) colours the artwork, the play button, the part of the slider already heard and
 * the «ألوان السورة» background, and moves into the next surah's colours with the recitation.
 *
 * While the reader looks through the ayahs of a phone held upright, a small bar stands in for the controls
 * (browse-bar.tsx): the list gets their room, and gives it back with the way back to the voice.
 *
 * Left alone while the voice is heard, the header and the controls fade away and the ayah fills the screen over the
 * scene, which moves slowly behind it (rest.ts, ayah.tsx, sky.tsx).
 *
 * Its [player] belongs to the reader, so the recitation goes on when this screen closes and the reader shows it in
 * its dock. The screen shows the recitation in the system's media controls while it is open (media.ts).
 */

import {
  ArrowLeft,
  AudioLines,
  ChevronDown,
  Download,
  MoonStar,
  Palette,
  Pause,
  Play,
  Repeat,
  Shuffle,
  SkipBack,
  SkipForward,
} from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type RefObject,
  useEffect,
  useEffectEvent,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { IndexIcon } from "@/components/index-icon";
import { RadioSetIcon } from "@/components/radio-set-icon";
import { formatNumber } from "@/lib/format";
import { notify } from "../notice";
import { forget } from "../opening";
import { afterRelease, primaryPress } from "../pointers";
import { Sheet, SheetLook } from "../sheet";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { WavySlider } from "../wavy-slider";
import { AyahStages, pageWith } from "./ayah";
import { AyahActions } from "./ayah-actions";
import { type AyahScroller, type Browsing, following } from "./ayah-scroll";
import { BrowseBar } from "./browse-bar";
import { Dial } from "./dial";
import { Downloads } from "./downloads";
import { ExcerptStrip, useExcerptLabels } from "./excerpts";
import { juzOf } from "./labels";
import { paletteStyle } from "./palettes";
import { heardVoice, type Player, progressOf, type RecitationState as State } from "./player";
import { ReciterSheet } from "./reciter-sheet";
import { recitedSurahs } from "./reciters";
import { reachOf } from "./repeat";
import { type Passage, passageAt, RepeatPicker, reaching, useRangeLabel } from "./repeat-picker";
import { RepeatProgress, useRepeatNotice, useRound } from "./repeat-progress";
import { useRest } from "./rest";
import { ShuffleSheet, shuffleNames } from "./shuffle";
import { Backdrop, type Scene, savedScene, saveScene, scenes, useSky } from "./sky";
import { SpeedSheet } from "./speed-sheet";
import { SurahList, useSurahDetails } from "./surah-list";
import { TimerSheet, useTimerLabel } from "./timer";
import "./listening.css";

type Panel = "surahs" | "reciter" | "speed" | "shuffle" | "timer" | "downloads" | "background";

/** Who recites and how fast, as the two halves of one card: each opens its own choices. */
function ReciterCard({ state, open }: { state: State; open: (panel: Panel) => void }) {
  const t = useTranslations("ListeningUi");
  const voice = heardVoice(state);
  const name = voice?.name ?? "";
  const speed = t("speed", { value: formatNumber(state.speed) });
  return (
    <div className="listen-card">
      <button
        type="button"
        className="listen-reciter"
        aria-label={t("reciterCard", { name })}
        onClick={() => open("reciter")}
      >
        <span className="listen-voice" aria-hidden="true">
          <AudioLines />
        </span>
        <span className="min-w-0 flex-1 text-start" aria-hidden="true">
          {/* The tag shares the line of the label: beside the name it would cut a long one short. */}
          <span className="flex items-center gap-2 text-xs">
            <span className="opacity-90">{t("reciter")}</span>
            {voice?.recording && <span className="recording-tag">{voice.recording}</span>}
          </span>
          <span className="block truncate font-semibold text-base">{voice?.person}</span>
        </span>
        <ChevronDown className="size-5 shrink-0" aria-hidden="true" />
      </button>
      <button
        type="button"
        className="listen-speed"
        data-golden={state.speed !== 1 || undefined}
        aria-label={t("speedCard", { speed })}
        onClick={() => open("speed")}
      >
        {speed}
      </button>
    </div>
  );
}

/**
 * A drag previews the destination; only letting go moves the recitation. The part already heard waves while the
 * voice is heard and lies flat while paused or with reduced motion (wavy-slider.tsx). A `Slider` of @ui-sdk/react: the
 * arrows step an ayah, Page Up and Page Down ten, Home and End go to the first and the last.
 */
function AyahSlider({
  state,
  player,
  asked,
}: {
  state: State;
  player: Player;
  /** The reader moved the voice from here: the ayahs go along, also when they were scrolled away. */
  asked: () => void;
}) {
  const t = useTranslations("ListeningUi");
  const l = useTranslations("Listening");
  const e = useTranslations("Excerpts");
  const range = useRangeLabel();
  const { at, count } = progressOf(state, player.catalog);
  // While a passage is repeated the slider is that passage.
  const [from, to] = reachOf(state, player.catalog);
  const excerpt = state.excerpt?.info;
  const last = excerpt && formatNumber(excerpt.last);
  const ayahAt = (place: number) => formatNumber(excerpt?.ayahs[place - 1] ?? place);
  const [preview, seek] = useState<number>();
  const value = preview ?? at;
  const fraction = to > from ? (value - from) / (to - from) : 0;
  const go = (target: number) => {
    if (target !== at) {
      player.skip(target - at);
      asked();
    }
    seek(undefined);
  };
  return (
    <div>
      <WavySlider
        fraction={fraction}
        waving={state.phase === "playing" && preview === undefined}
        label={l("seek")}
        min={from}
        max={to}
        value={value}
        format={(place) =>
          last
            ? e("position", { ayah: ayahAt(place), last })
            : l("position", { ayah: ayahAt(place), count: formatNumber(count) })
        }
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
      />
      {/* The slider says both numbers already. */}
      <div className="listen-pills" aria-hidden="true">
        <span className="heard">{t("ayah", { ayah: ayahAt(value) })}</span>
        {state.repeat && <RepeatProgress repeat={state.repeat} />}
        <span>
          {last
            ? e("until", { last })
            : to - from + 1 < count
              ? range(from, to)
              : t("of", { count: formatNumber(count) })}
        </span>
      </div>
    </div>
  );
}

/** The recitation is what this screen is for: its button is the largest, and squarer while it plays. */
function Transport({ state, player, asked }: { state: State; player: Player; asked: () => void }) {
  const t = useTranslations("ListeningUi");
  const l = useTranslations("Listening");
  const { phase } = state;
  const { at } = progressOf(state, player.catalog);
  const [first, last] = reachOf(state, player.catalog);
  const active = phase === "playing" || phase === "loading";
  const step = (delta: number) => {
    player.skip(delta);
    asked();
  };
  const playLabel = active ? l("pause") : phase === "error" ? t("retry") : l("play");
  return (
    <div className="listen-transport">
      <button
        type="button"
        className="listen-step"
        disabled={at <= first}
        aria-label={l("previous")}
        title={l("previous")}
        onClick={() => step(-1)}
      >
        <SkipBack className="rtl:rotate-180" fill="currentColor" />
      </button>
      <button
        type="button"
        className="listen-play"
        data-active={active || undefined}
        aria-label={playLabel}
        title={playLabel}
        onClick={active ? player.pause : player.play}
      >
        {phase === "loading" && <span className="listen-loading" aria-hidden="true" />}
        {active ? <Pause fill="currentColor" /> : <Play fill="currentColor" />}
      </button>
      <button
        type="button"
        className="listen-step"
        disabled={at >= last}
        aria-label={l("next")}
        title={l("next")}
        onClick={() => step(1)}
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
function SceneActions({
  state,
  open,
  onRepeat,
  repeatTile,
}: {
  state: State;
  open: (panel: Panel) => void;
  onRepeat: () => void;
  repeatTile: RefObject<HTMLButtonElement | null>;
}) {
  const t = useTranslations("ListeningUi");
  const r = useTranslations("Repeat");
  const timer = useTimerLabel(state);
  const said = useRound();
  const round = state.repeat && said(state.repeat);
  return (
    <div className="listen-tiles">
      {!state.excerpt && (
        <button
          ref={repeatTile}
          type="button"
          data-active={round ? true : undefined}
          aria-label={round ? r("tileSpoken", { round: round.spoken }) : r("tile")}
          onClick={onRepeat}
        >
          <Repeat aria-hidden="true" />
          <span aria-hidden="true">{round?.shown ?? r("tile")}</span>
        </button>
      )}
      {!state.excerpt && (
        <button
          type="button"
          data-active={state.shuffle !== "off" || undefined}
          onClick={() => open("shuffle")}
        >
          <Shuffle className="rtl:rotate-180" aria-hidden="true" />
          {state.shuffle === "off" ? t("shuffle") : t(shuffleNames[state.shuffle])}
        </button>
      )}
      <button
        type="button"
        data-active={state.timer !== "off" || undefined}
        aria-label={timer.spoken}
        onClick={() => open("timer")}
      >
        <MoonStar aria-hidden="true" />
        <span aria-hidden="true">{timer.shown}</span>
      </button>
      {!state.excerpt && (
        <button type="button" onClick={() => open("downloads")}>
          <Download aria-hidden="true" />
          {t("downloads")}
        </button>
      )}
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
  choose,
  onClose,
}: {
  scene: Scene;
  phase: number;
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
              <Backdrop scene={id} phase={phase} className="listen-thumb" />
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
  choosing,
  covered,
  onTafsir,
  onRadio,
  onExit,
}: {
  catalog: Catalog;
  page: ReaderPage;
  player: Player;
  /** It opens on «القارئ» or «سرعة التلاوة», which the search of Settings leads to. */
  choosing: "reciter" | "speed" | undefined;
  /** A sheet of the reader stands over it: the tafsir of an ayah. */
  covered: boolean;
  onTafsir: (ayah: Ayah, source: ReaderPage) => void;
  onRadio: () => void;
  onExit: () => void;
}) {
  const t = useTranslations("ListeningUi");
  const l = useTranslations("Listening");
  const surahDetails = useSurahDetails(catalog);
  const state = useSyncExternalStore(player.subscribe, player.snapshot);
  const [panel, show] = useState<Panel | undefined>(choosing);
  const [scene, setScene] = useState<Scene>(savedScene);
  const phase = useSky();
  const screen = useRef<HTMLDivElement>(null);
  const heard = state.phase === "playing" || state.phase === "loading";
  const [picking, setPicking] = useState<Passage>();
  const [browsing, setBrowsing] = useState<Browsing>(following);
  const scroller = useRef<AyahScroller>(null);
  const asked = () => scroller.current?.ask();
  const [held, setHeld] = useState<{ ayah: number; place: number; excerpt: string | undefined }>();
  const alone = !panel && !picking && !held && !covered && !browsing.browsing;
  const resting = useRest(heard && alone, screen);
  useRepeatNotice(player);
  const repeatTile = useRef<HTMLButtonElement>(null);
  const picked = useRef(false);
  const endPicking = () => {
    picked.current = true;
    setPicking(undefined);
  };
  // The focus goes back to the tile, which is not there before the controls are.
  useEffect(() => {
    if (picking || !picked.current) return;
    picked.current = false;
    repeatTile.current?.focus({ preventScroll: true });
  }, [picking]);
  // Before the reader's own Escape, which leaves the screen (reader.tsx).
  const onEscape = useEffectEvent((e: KeyboardEvent) => {
    if (e.key !== "Escape" || e.defaultPrevented || panel) return;
    e.preventDefault();
    endPicking();
  });
  useEffect(() => {
    if (!picking) return;
    document.addEventListener("keydown", onEscape);
    return () => document.removeEventListener("keydown", onEscape);
  }, [picking]);
  const { surah, ayah } = state;
  const excerpt = state.excerpt?.info;
  const { detail } = useExcerptLabels(catalog);
  const info = catalog.surahs[surah - 1];
  // The voice went on to another surah or recording, whose ayah at that place is another one.
  if (held && (Math.floor(held.ayah / 1000) !== surah || held.excerpt !== excerpt?.id))
    setHeld(undefined);
  const listen = (place: number) => {
    player.listenFrom(place);
    asked();
  };
  const pick = (ayah?: number) => setPicking(passageAt(state, catalog, ayah));
  const passage = picking && !excerpt && picking.surah === surah ? picking : undefined;
  /** The keyboard goes on from the ayah when what it stood on goes. */
  const comeBack = () => {
    const row = screen.current?.querySelector<HTMLElement>(".listen-text[aria-current]");
    asked();
    row?.focus({ preventScroll: true });
  };
  // Its page may come late: by then the reader may have left the screen, or opened something else on it.
  const tafsir = useRef<number>(undefined);
  const busy = panel !== undefined || picking !== undefined || held !== undefined;
  useEffect(() => {
    if (!busy) return;
    tafsir.current = undefined;
    forget();
  }, [busy]);
  useEffect(
    () => () => {
      tafsir.current = undefined;
    },
    [],
  );
  const openTafsir = (key: number) => {
    tafsir.current = key;
    const wanted = () => tafsir.current === key;
    pageWith(catalog, Math.floor(key / 1000), key % 1000).then(
      ({ ayah, source }) => wanted() && onTafsir(ayah, source),
      () => wanted() && notify(t("unavailable")),
    );
  };
  const juz = juzOf(catalog, surah, ayah);
  const details = excerpt
    ? [detail(excerpt)]
    : [juz && t("juz", { juz: formatNumber(juz) }), surahDetails(surah)];
  const close = () => show(undefined);
  return (
    <div
      ref={screen}
      className="reader listening"
      data-scene={scene}
      data-resting={resting || undefined}
      data-playing={state.phase === "playing"}
      data-browsing={(browsing.browsing && !picking) || undefined}
      style={paletteStyle(surah)}
    >
      <Backdrop scene={scene} phase={phase} className="listen-screen-backdrop" />
      <header className="listen-header">
        <button
          type="button"
          className="listen-round"
          aria-label={t("back")}
          title={t("back")}
          onClick={picking ? endPicking : onExit}
        >
          <ArrowLeft className="rtl:rotate-180" />
        </button>
        <div className="flex min-w-0 flex-1 flex-col">
          <h1 className="truncate">{l("surah", { name: info?.name ?? "" })}</h1>
          <p className="truncate">{details.filter(Boolean).join(" · ")}</p>
        </div>
        <button
          type="button"
          className="listen-round listen-door"
          aria-label={t("radio")}
          title={t("radio")}
          onClick={onRadio}
        >
          <RadioSetIcon />
        </button>
        <button
          type="button"
          className="listen-round"
          aria-label={t("surahs")}
          title={t("surahs")}
          onClick={() => {
            // It may lead to another surah than the passage is in.
            setPicking(undefined);
            show("surahs");
          }}
        >
          <IndexIcon />
        </button>
      </header>
      <AyahStages
        player={player}
        page={page}
        state={state}
        name={info?.name ?? ""}
        resting={resting}
        browsing={browsing}
        chosen={passage && [passage.from, passage.to]}
        scroller={scroller}
        onBrowsing={setBrowsing}
        onPress={(place) => (passage ? setPicking(reaching(passage, place)) : listen(place))}
        onHold={(place) => {
          if (!picking)
            setHeld({
              ayah: surah * 1000 + (excerpt?.ayahs[place - 1] ?? place),
              place,
              excerpt: excerpt?.id,
            });
        }}
        comeBack={comeBack}
      />
      {browsing.browsing && !picking && (
        <BrowseBar player={player} state={state} browsing={browsing} comeBack={comeBack} />
      )}
      <div className="listen-controls">
        {state.phase === "error" && (
          <div className="listen-error" role="alert">
            <button type="button" onClick={player.play}>
              {t("audioFailed")}
            </button>
          </div>
        )}
        {picking && !excerpt ? (
          <RepeatPicker
            player={player}
            state={state}
            passage={picking}
            onChange={setPicking}
            onDone={asked}
            onClose={endPicking}
          >
            <Transport state={state} player={player} asked={asked} />
          </RepeatPicker>
        ) : (
          <>
            <ReciterCard state={state} open={show} />
            <AyahSlider key={excerpt?.id ?? surah} state={state} player={player} asked={asked} />
            <Transport state={state} player={player} asked={asked} />
            <SceneActions
              state={state}
              open={show}
              onRepeat={() => pick()}
              repeatTile={repeatTile}
            />
            {excerpt ? (
              <ExcerptStrip player={player} current={excerpt} />
            ) : (
              <Dial
                surahs={recitedSurahs(state.reader, catalog)}
                current={surah}
                tune={(n) => player.tune(n)}
              />
            )}
          </>
        )}
      </div>
      {/* The sheets wear the scene's colours, as the native ListeningSheetTheme.kt. */}
      <SheetLook value={{ className: "listening-sheet", style: paletteStyle(surah) }}>
        {held && (
          <AyahActions
            catalog={catalog}
            ayah={held.ayah}
            onListen={() => listen(held.place)}
            onRepeat={excerpt ? undefined : () => pick(held.ayah % 1000)}
            onTafsir={() => openTafsir(held.ayah)}
            onClose={() => setHeld(undefined)}
          />
        )}
        {panel === "surahs" && (
          <SurahList
            catalog={catalog}
            player={player}
            onClose={close}
            onChoose={(n) => {
              // The surah being heard goes on as it is instead of starting its ayah over.
              if (excerpt || n !== surah || state.phase !== "playing") player.tune(n);
              close();
            }}
          />
        )}
        {panel === "reciter" && <ReciterSheet player={player} onClose={close} />}
        {panel === "speed" && <SpeedSheet player={player} onClose={close} />}
        {panel === "shuffle" && <ShuffleSheet player={player} onClose={close} />}
        {panel === "timer" && <TimerSheet player={player} catalog={catalog} onClose={close} />}
        {panel === "downloads" && (
          <Downloads reader={state.reader} catalog={catalog} onClose={close} />
        )}
        {panel === "background" && (
          <BackgroundSheet
            scene={scene}
            phase={phase}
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
