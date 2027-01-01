import { MoonStar, Pause, Play, SkipBack, SkipForward, Star } from "lucide-react";
import { useTranslations } from "next-intl";
import { type CSSProperties, useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { programBeside } from "@/lib/quran/radio";
import { Equalizer } from "../listening/equalizer";
import { isStarred, toggleStar, useFavorites } from "../listening/favorites";
import { NamedChoice } from "../listening/named-choice";
import { coloursOf } from "../listening/palettes";
import { useTimerLabel } from "../listening/timer";
import { Sheet, SheetLook } from "../sheet";
import { everyWhileSeen } from "../visible-interval";
import { WavySlider } from "../wavy-slider";
import { RadioCover } from "./cover";
import { useHeardLine } from "./labels";
import { Header, Scene } from "./parts";
import type { RadioPlayer, RadioState } from "./player";
import { paletteOf } from "./sections";

/**
 * What is heard, filling the screen (native `radio/RadioPlayerScreen.kt`): its cover or its picture over what plays it,
 * or beside it where the listening mode has its ayah (listening.css).
 */
export function RadioScreen({
  radio,
  state,
  onBack,
}: {
  radio: RadioPlayer;
  state: RadioState;
  onBack: () => void;
}) {
  const t = useTranslations("Radio");
  const ui = useTranslations("ListeningUi");
  const l = useTranslations("Listening");
  const { program, playing, loading, held, failure } = state;
  const { radio: starred } = useFavorites();
  const star = isStarred({ radio: starred }, "radio", program.id);
  const line = useHeardLine(state);
  const timer = useTimerLabel({ timer: state.timer, excerpt: undefined });
  const [timing, setTiming] = useState(false);
  const label = playing ? l("pause") : t("play", { name: program.name });
  const look = coloursOf(paletteOf(program.section));
  return (
    <Scene section={program.section}>
      <Header title={t(`sections.${program.section}`)} onBack={onBack} />
      <div className="radio-stage">
        {program.picture && (playing || held) ? (
          <Picture radio={radio} ratio={state.ratio} />
        ) : (
          <RadioCover section={program.section} className="radio-cover" />
        )}
      </div>
      <div className="listen-controls">
        <div className="radio-now">
          <h2>{program.name}</h2>
          <p role={failure && "alert"}>
            {/* A picture shows by itself that it goes on. */}
            {playing && !loading && !program.picture && <Equalizer />}
            {line}
          </p>
        </div>
        {!program.live && (
          <PlaceSlider key={program.id} radio={radio} moving={playing && !loading} />
        )}
        <div className="listen-transport">
          <button
            type="button"
            className="listen-step"
            disabled={!programBeside(program, -1)}
            aria-label={t("previous")}
            title={t("previous")}
            onClick={() => radio.step(-1)}
          >
            <SkipBack className="rtl:rotate-180" fill="currentColor" />
          </button>
          <button
            type="button"
            className="listen-play"
            data-active={playing || undefined}
            aria-label={label}
            title={label}
            onClick={radio.toggle}
          >
            {loading && <span className="listen-loading" aria-hidden="true" />}
            {playing ? <Pause fill="currentColor" /> : <Play fill="currentColor" />}
          </button>
          <button
            type="button"
            className="listen-step"
            disabled={!programBeside(program, 1)}
            aria-label={t("next")}
            title={t("next")}
            onClick={() => radio.step(1)}
          >
            <SkipForward className="rtl:rotate-180" fill="currentColor" />
          </button>
        </div>
        <div className="listen-tiles">
          <button
            type="button"
            data-active={state.timer !== "off" || undefined}
            aria-label={timer.spoken}
            onClick={() => setTiming(true)}
          >
            <MoonStar aria-hidden="true" />
            <span aria-hidden="true">{timer.shown}</span>
          </button>
          <button
            type="button"
            data-active={star || undefined}
            onClick={() => toggleStar("radio", program.id)}
          >
            <Star aria-hidden="true" fill={star ? "currentColor" : "none"} />
            {t(star ? "starred" : "star")}
          </button>
        </div>
      </div>
      <SheetLook value={{ className: "listening-sheet", style: look }}>
        {timing && (
          <Sheet title={ui("timer")} onClose={() => setTiming(false)}>
            <div className="flex flex-col gap-4 p-4">
              <p className="text-sm">{t("timerDetail")}</p>
              <TimerChoices
                running={state.timer !== "off"}
                choose={(minutes) => {
                  radio.setTimer(minutes);
                  setTiming(false);
                }}
              />
            </div>
          </Sheet>
        )}
      </SheetLook>
    </Scene>
  );
}

/** By the minutes, as a station has no end to wait for. Which of them runs is said on the button. */
function TimerChoices({
  running,
  choose,
}: {
  running: boolean;
  choose: (minutes: number) => void;
}) {
  const t = useTranslations("Radio");
  const ui = useTranslations("ListeningUi");
  return (
    <div className="listen-choices">
      {([15, 30, 60] as const).map((minutes) => (
        <NamedChoice
          key={minutes}
          label={ui(`timer${minutes}`)}
          note={ui("timerMinutes", { minutes: formatNumber(minutes) })}
          pressed={false}
          onClick={() => choose(minutes)}
        />
      ))}
      <NamedChoice
        label={ui("timerOff")}
        note={t("timerContinues")}
        pressed={!running}
        onClick={() => choose(0)}
      />
    </div>
  );
}

/**
 * The element that plays the channel or the video, as large as it fits. It stops with the screen, and when the page is
 * hidden: a picture would be fetched and decoded for nobody.
 */
function Picture({ radio, ratio = 16 / 9 }: { radio: RadioPlayer; ratio: number | undefined }) {
  const place = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const { picture } = radio;
    place.current?.append(picture);
    const hide = () => document.hidden && radio.leavePicture();
    document.addEventListener("visibilitychange", hide);
    return () => {
      document.removeEventListener("visibilitychange", hide);
      picture.remove();
      // Not when it comes back in the same breath, as React's strict mode has it do.
      setTimeout(() => picture.isConnected || radio.leavePicture());
    };
  }, [radio]);
  return (
    <div ref={place} className="radio-picture" style={{ "--ratio": ratio } as CSSProperties} />
  );
}

/** «١٢:٠٥», with the hours only where there are some. */
function clock(seconds: number): string {
  const all = Math.floor(seconds);
  const parts = [Math.floor(all / 3600), Math.floor(all / 60) % 60, all % 60];
  return (parts[0] ? parts : parts.slice(1))
    .map((part, i) => formatNumber(part).padStart(i ? 2 : 1, formatNumber(0)))
    .join(":");
}

/**
 * Where a recording or a video is, asked for once a second while it moves. A drag previews the place, and letting go
 * goes there.
 */
function PlaceSlider({ radio, moving }: { radio: RadioPlayer; moving: boolean }) {
  const t = useTranslations("Radio");
  const read = () => ({ place: radio.place, length: radio.length });
  const [{ place, length }, setAt] = useState(read);
  const [preview, seek] = useState<number>();
  useEffect(() => {
    // A length that was known stays while the connection is made again.
    const look = () =>
      setAt((last) => ({ place: radio.place, length: radio.length ?? last.length }));
    if (moving) return everyWhileSeen(1000, look);
    look();
  }, [radio, moving]);
  const value = Math.min(preview ?? place, length ?? 0);
  return (
    <div>
      <WavySlider
        fraction={length ? value / length : 0}
        waving={moving && preview === undefined}
        label={t("place")}
        min={0}
        max={Math.max(1, Math.floor(length ?? 1))}
        value={Math.floor(value)}
        disabled={!length}
        format={(at) => t("placeOf", { place: clock(at), length: clock(length ?? 0) })}
        onValueChange={seek}
        onValueCommit={(to: number) => {
          radio.seekTo(to);
          setAt({ place: to, length });
          seek(undefined);
        }}
      />
      {/* The slider says both already. */}
      <div className="radio-times" aria-hidden="true">
        <span>{clock(value)}</span>
        {length !== undefined && <span>{clock(length)}</span>}
      </div>
    </div>
  );
}
