import { ArrowLeft, Pause, Play, Radio } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useLayoutEffect, useRef } from "react";
import type { RadioSection } from "@/lib/quran/radio";
import { Equalizer } from "../listening/equalizer";
import { coloursOf } from "../listening/palettes";
import { useHeardLine } from "./labels";
import type { RadioState } from "./player";
import { ink, paletteOf } from "./sections";

/** A screen of «الإذاعة» in the colours of a section, or in ink where nothing of one is shown alone. */
export function Scene({ section, children }: { section?: RadioSection; children: ReactNode }) {
  return (
    <div className="reader listening radio" style={coloursOf(section ? paletteOf(section) : ink)}>
      {children}
    </div>
  );
}

/** The way back with the title, which takes the focus: the button that led here is gone. */
export function Header({
  title,
  onBack,
  children,
}: {
  title: string;
  onBack: () => void;
  children?: ReactNode;
}) {
  const t = useTranslations("ListeningUi");
  const heading = useRef<HTMLHeadingElement>(null);
  useLayoutEffect(() => heading.current?.focus({ preventScroll: true }), []);
  return (
    <header className="listen-header">
      <button
        type="button"
        className="listen-round"
        aria-label={t("back")}
        title={t("back")}
        onClick={onBack}
      >
        <ArrowLeft className="rtl:rotate-180" aria-hidden="true" />
      </button>
      <h1 ref={heading} tabIndex={-1} className="min-w-0 flex-1 truncate">
        {title}
      </h1>
      {children}
    </header>
  );
}

/** The name of what is heard over the line about it: a press on them, or around them, opens the player. */
export function HeardWords({ state, open }: { state: RadioState; open: () => void }) {
  const t = useTranslations("Radio");
  const line = useHeardLine(state);
  return (
    <button type="button" className="radio-words" title={t("openPlayer")} onClick={open}>
      <span className="radio-name">{state.program.name}</span>
      <span className="radio-note" role={state.failure && "alert"}>
        {line}
      </span>
    </button>
  );
}

/** Round, and squarer while it plays. What is being reached turns behind the sign. */
export function PlayButton({ state, toggle }: { state: RadioState; toggle: () => void }) {
  const t = useTranslations("Radio");
  const l = useTranslations("Listening");
  const { playing, loading, program } = state;
  const label = playing ? l("pause") : t("play", { name: program.name });
  return (
    <button
      type="button"
      className="listen-play radio-play"
      data-active={playing || undefined}
      aria-label={label}
      title={label}
      onClick={toggle}
    >
      {loading && <span className="listen-loading" aria-hidden="true" />}
      {playing ? <Pause fill="currentColor" /> : <Play fill="currentColor" />}
    </button>
  );
}

/** What is heard, under the lists, for as long as there is something to go back to. */
export function MiniPlayer({
  state,
  toggle,
  open,
}: {
  state: RadioState;
  toggle: () => void;
  open: () => void;
}) {
  return (
    <div className="radio-mini" style={coloursOf(paletteOf(state.program.section))}>
      <span className="radio-heard" aria-hidden="true">
        {state.playing && !state.loading ? <Equalizer /> : <Radio />}
      </span>
      <HeardWords state={state} open={open} />
      <PlayButton state={state} toggle={toggle} />
    </div>
  );
}
