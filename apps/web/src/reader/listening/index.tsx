import {
  ArrowLeft,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  CloudDownload,
  LoaderCircle,
  MoonStar,
  Pause,
  Image as Picture,
  Play,
  SkipBack,
  SkipForward,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { reciterIds } from "@/lib/quran";
import { readData } from "../data";
import { rowClass } from "../navigation/common";
import { recall, remember } from "../settings";
import { Sheet } from "../sheet";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { Dial } from "./dial";
import { Downloads } from "./downloads";
import { Player } from "./player";
import { Landscape, palette, scenes, useSky } from "./sky";
import "./listening.css";

const timers = { off: 0, end: 0, quarter: 15, half: 30, hour: 60 };
type Choice = keyof typeof timers;
type Panel = "timer" | "selectReciter" | "background" | "download";

function Verse({ page, id }: { page: ReaderPage; id: number }) {
  const t = useTranslations("Listening");
  const r = useTranslations("Reader");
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
  const text = index?.get(id) ?? page.ayahs.find((row) => row.key === id)?.text;
  return (
    <div className="listen-verse" key={id} aria-live="polite">
      {text ? (
        <p
          className="quran-font"
          data-length={text.length > 260 ? "long" : text.length > 105 ? "medium" : "short"}
        >
          {text}
        </p>
      ) : failed || index ? (
        <button
          type="button"
          className="m-auto"
          onClick={() => {
            fail(false);
            set(undefined);
          }}
        >
          {t("textError")} · {r("retry")}
        </button>
      ) : (
        <LoaderCircle className="m-auto animate-spin" aria-label={r("loading")} />
      )}
    </div>
  );
}

function TimerLabel({ timer }: { timer: string | number }) {
  const t = useTranslations("Listening");
  const [now, set] = useState(Date.now);
  useEffect(() => {
    if (typeof timer !== "number") return;
    const interval = window.setInterval(() => set(Date.now()), 1000);
    return () => clearInterval(interval);
  }, [timer]);
  if (timer === "off") return null;
  if (typeof timer !== "number") return t("end");
  return timer <= now
    ? t("finishing")
    : t("remaining", { minutes: formatNumber(Math.ceil((timer - now) / 60000)) });
}

export function Listening({
  catalog,
  page,
  onExit,
}: {
  catalog: Catalog;
  page: ReaderPage;
  onExit: () => void;
}) {
  const t = useTranslations("Listening");
  const tr = useTranslations("Training");
  const reader = useTranslations("Reader");
  const [player] = useState(() => new Player(catalog, page.ayahs[0]?.surah ?? 1));
  const state = useSyncExternalStore(player.subscribe, player.snapshot);
  const [panel, show] = useState<Panel>();
  const [scene, setScene] = useState(
    () => scenes.find((s) => s === recall("listening-scene")) ?? "sky",
  );
  const time = useSky();
  const [choice, choose] = useState<Choice>("off");
  const { surah, ayah, phase, timer } = state;
  const current = catalog.surahs[surah - 1];
  const count = current?.count ?? 1;
  const [preview, seek] = useState<number>();
  const titles: Record<string, string> = {
    husary: tr("readers.husary"),
    minshawi: tr("readers.minshawi"),
    alafasy: tr("readers.alafasy"),
    abdulbasit: tr("readers.abdulbasit"),
    sudais: tr("readers.sudais"),
    shuraym: tr("readers.shuraym"),
  };
  const name = titles[state.reader] ?? "";
  const title = t("surah", { name: current?.name ?? "" });
  const position = t("position", {
    ayah: formatNumber(preview ?? ayah),
    count: formatNumber(count),
  });
  const playing = phase === "playing";
  const active = playing || phase === "loading";
  const close = () => show(undefined);
  useEffect(() => player.connect(), [player]);
  useEffect(() => {
    if (!navigator.mediaSession || typeof MediaMetadata === "undefined") return;
    navigator.mediaSession.metadata = new MediaMetadata({
      title: `${title} · ${formatNumber(ayah)}`,
      artist: name,
    });
    navigator.mediaSession.playbackState = playing ? "playing" : "paused";
  }, [title, name, ayah, playing]);
  return (
    <div
      className="reader listening"
      data-scene={scene}
      data-playing={playing}
      style={palette(scene, time)}
    >
      <Landscape scene={scene} time={time} />
      <header>
        <button type="button" aria-label={t("exit")} onClick={onExit}>
          <ArrowLeft className="rtl:rotate-180" />
          <span className="hidden sm:inline">{reader("listening")}</span>
        </button>
        <div className="flex items-center">
          <button
            type="button"
            aria-label={t("background")}
            title={t("background")}
            onClick={() => show("background")}
          >
            <Picture />
          </button>
          <button
            type="button"
            aria-label={t("download")}
            title={t("download")}
            onClick={() => show("download")}
          >
            <CloudDownload />
          </button>
          <button
            type="button"
            aria-label={t("timer")}
            title={t("timer")}
            aria-pressed={timer !== "off"}
            onClick={() => show("timer")}
          >
            <MoonStar />
            <TimerLabel timer={timer} />
          </button>
        </div>
      </header>
      <div className="listen-title">
        <h1 className="quran-font">{title}</h1>
        <button type="button" aria-label={t("selectReciter")} onClick={() => show("selectReciter")}>
          {name} <ChevronDown size={16} />
        </button>
      </div>
      <Verse page={page} id={surah * 1000 + ayah} />
      <div className="listen-controls">
        {phase === "error" && <p role="alert">{tr("audioError")}</p>}
        <div className="listen-progress">
          <span>{position}</span>
          <input
            type="range"
            min={1}
            max={count}
            value={preview ?? ayah}
            aria-label={t("seek")}
            aria-valuetext={position}
            onChange={(e) => seek(e.target.valueAsNumber)}
            onPointerCancel={() => seek(undefined)}
            onBlur={() => seek(undefined)}
            onPointerUp={(e) => {
              player.skip(e.currentTarget.valueAsNumber - ayah);
              seek(undefined);
            }}
            onKeyUp={(e) => {
              player.skip(e.currentTarget.valueAsNumber - ayah);
              seek(undefined);
            }}
          />
        </div>
        <div className="listen-transport">
          <button
            type="button"
            disabled={surah === 1}
            aria-label={t("previousSurah")}
            onClick={() => player.tune(surah - 1)}
          >
            <SkipBack className="rtl:rotate-180" fill="currentColor" />
          </button>
          <button
            type="button"
            disabled={ayah === 1}
            aria-label={t("previous")}
            onClick={() => player.skip(-1)}
          >
            <ChevronLeft className="rtl:rotate-180" />
          </button>
          <button
            type="button"
            className="listen-play"
            aria-label={active ? t("pause") : t("play")}
            onClick={active ? player.pause : player.play}
          >
            {phase === "loading" ? (
              <LoaderCircle className="animate-spin" aria-label={t("loading")} />
            ) : playing ? (
              <Pause fill="currentColor" />
            ) : (
              <Play fill="currentColor" />
            )}
          </button>
          <button
            type="button"
            disabled={ayah === count}
            aria-label={t("next")}
            onClick={() => player.skip(1)}
          >
            <ChevronRight className="rtl:rotate-180" />
          </button>
          <button
            type="button"
            disabled={surah === catalog.surahs.length}
            aria-label={t("nextSurah")}
            onClick={() => player.tune(surah + 1)}
          >
            <SkipForward className="rtl:rotate-180" fill="currentColor" />
          </button>
        </div>
        <Dial catalog={catalog} current={surah} tune={(n) => player.tune(n)} />
      </div>
      {panel === "download" ? (
        <Downloads reader={state.reader} name={name} catalog={catalog} onClose={close} />
      ) : (
        panel && (
          <Sheet title={t(panel)} onClose={close}>
            <div className="p-3">
              {panel === "selectReciter" &&
                reciterIds().map((id) => (
                  <button
                    type="button"
                    className={rowClass}
                    key={id}
                    aria-pressed={state.reader === id}
                    onClick={() => {
                      player.setReader(id);
                      close();
                    }}
                  >
                    {titles[id]}
                    {state.reader === id && <Check className="ms-auto text-primary" />}
                  </button>
                ))}
              {panel === "timer" && (
                <>
                  <p className="p-3 text-sm text-muted-foreground">{t("timerInfo")}</p>
                  {(Object.keys(timers) as Choice[]).map((id) => {
                    const selected = (timer === "off" ? "off" : choice) === id;
                    return (
                      <button
                        key={id}
                        type="button"
                        className={rowClass}
                        aria-pressed={selected}
                        onClick={() => {
                          choose(id);
                          player.setTimer(
                            id === "off" || id === "end" ? id : Date.now() + timers[id] * 60000,
                          );
                          close();
                        }}
                      >
                        {t(id)}
                        {selected && <Check className="ms-auto text-primary" />}
                      </button>
                    );
                  })}
                </>
              )}
              {panel === "background" && (
                <>
                  {scenes.map((id) => (
                    <button
                      key={id}
                      type="button"
                      className={rowClass}
                      aria-pressed={scene === id}
                      onClick={() => {
                        setScene(id);
                        remember("listening-scene", id);
                        close();
                      }}
                    >
                      <span className="listen-swatch" style={palette(id, time)} />
                      {t(id)}
                      {scene === id && <Check className="ms-auto text-primary" />}
                    </button>
                  ))}
                  <p className="p-3 text-sm text-muted-foreground">{t("skyInfo")}</p>
                </>
              )}
            </div>
          </Sheet>
        )
      )}
    </div>
  );
}
