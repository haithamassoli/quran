import {
  Slider,
  SliderControl,
  SliderIndicator,
  SliderThumb,
  SliderTrack,
} from "@ui-sdk/react/slider";
import { Toggle } from "@ui-sdk/react/toggle";
import { Minus, Plus, Search, X } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type RefObject,
  useId,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { formatNumber } from "@/lib/format";
import type { CatalogReciter } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { ChoiceGroup } from "../choice-group";
import { Sheet } from "../sheet";
import { type Player, quickSpeeds, recitationSpeed, speedRange } from "./player";
import { searchReciters } from "./reciters";
import { useTransfers, voiceSource } from "./saved";
import "./reciter-sheet.css";

/**
 * «القارئ والسرعة» (native ListeningSpeed.kt and ListeningReciters.kt): the speed ([SpeedPicker]), then the 57
 * reciters with a search. Neither choice closes the sheet: the voice answers at once and the reader goes on until it
 * sounds right; «تم» closes it.
 */
export function ReciterSheet({ player, onClose }: { player: Player; onClose(): void }) {
  const t = useTranslations("Audio");
  const ids = useId();
  const state = useSyncExternalStore(player.subscribe, player.snapshot, player.snapshot);
  const [query, setQuery] = useState("");
  // The voice chosen when the sheet opened leads the list and stays there while it is open: a row that jumped to
  // the top under the reader's pointer would be lost.
  const [opened] = useState(state.reader);
  const reciters = useMemo(
    () => searchReciters(query).sort((a, b) => Number(b.id === opened) - Number(a.id === opened)),
    [query, opened],
  );
  const transfers = useTransfers(player.catalog);
  return (
    <Sheet
      title={t("voice")}
      onClose={onClose}
      actions={
        <button type="button" className="pill" onClick={onClose}>
          {t("done")}
        </button>
      }
    >
      {/* On a phone on its side the speed and the reciters are side by side, each scrolling (reader.css). */}
      <div className="sheet-split gap-6 p-4">
        <div className="sheet-pane">
          <SpeedPicker speed={state.speed} onSpeed={(speed) => player.setSpeed(speed)} />
        </div>
        <div className="sheet-pane">
          <section className="grid gap-2" aria-labelledby={`${ids}-reciter`}>
            <h3 id={`${ids}-reciter`} className="font-semibold">
              {t("reciter")}
            </h3>
            <ReciterSearch query={query} onQuery={setQuery} />
            {!reciters.length && (
              <p role="status" className="py-4 text-center text-muted-foreground">
                {t("none")}
              </p>
            )}
            <div role="radiogroup" aria-labelledby={`${ids}-reciter`} className="grid gap-0.5">
              {reciters.map((reciter) => (
                <ReciterRow
                  key={reciter.id}
                  reciter={reciter}
                  group={`${ids}-voice`}
                  selected={reciter.id === state.reader}
                  source={voiceSource(transfers[reciter.id], player.catalog)}
                  onChoose={() => player.setReader(reciter.id)}
                />
              ))}
            </div>
          </section>
        </div>
      </div>
    </Sheet>
  );
}

/**
 * «سرعة التلاوة»: the speed as one number between «أبطأ» and «أسرع» (0.05 a press), a slider under it from ٠٫٥× to
 * ٣×, and the usual paces one press away; none of them is pressed at a pace between them. Slower is at the start,
 * the right, as on the slider. Each change is heard at once.
 */
function SpeedPicker({ speed, onSpeed }: { speed: number; onSpeed(speed: number): void }) {
  const t = useTranslations("Audio");
  const id = useId();
  // Whole hundredths, so the slider's steps and the presets compare exactly.
  const percent = Math.round(speed * 100);
  const label = (value: number) => t("speedValue", { speed: formatNumber(value) });
  // What «أبطأ» and «أسرع» reached, read out: a screen reader stays on the button it presses. The slider and the
  // presets say their own value, so only the buttons speak here.
  const [spoken, speak] = useState("");
  // Emptied by the other controls, so a press that reaches the same speed again is still heard.
  const choose = (next: number) => {
    onSpeed(next);
    speak("");
  };
  const slower = useRef<HTMLButtonElement>(null);
  const faster = useRef<HTMLButtonElement>(null);
  // A step that reaches an end is disabled under the focus: the focus goes to the other step, as in the share
  // sheet's stepper (share/stepper.tsx), rather than back to the sheet.
  const handOver = useRef<RefObject<HTMLButtonElement | null>>(undefined);
  useLayoutEffect(() => {
    handOver.current?.current?.focus();
    handOver.current = undefined;
  });
  const step = (by: number) => {
    const next = recitationSpeed(speed + by * speedRange.step);
    const [from, to] = by < 0 ? [slower, faster] : [faster, slower];
    if (
      (next <= speedRange.min || next >= speedRange.max) &&
      document.activeElement === from.current
    ) {
      handOver.current = to;
    }
    onSpeed(next);
    speak(label(next));
  };
  return (
    <section className="grid gap-3" aria-labelledby={`${id}-speed`}>
      <div className="flex flex-wrap items-baseline gap-x-3">
        <h3 id={`${id}-speed`} className="font-semibold">
          {t("speed")}
        </h3>
        <p className="ms-auto text-sm text-muted-foreground">{t("speedHint")}</p>
      </div>
      <div className="speed-readout">
        <button
          ref={slower}
          type="button"
          className="speed-step"
          aria-label={t("slower")}
          title={t("slower")}
          disabled={speed <= speedRange.min}
          onClick={() => step(-1)}
        >
          <Minus aria-hidden="true" />
        </button>
        {/* The slider says it to a screen reader, and the live region below what the buttons reach. */}
        <output className="speed-value" aria-hidden="true">
          {label(speed)}
        </output>
        <button
          ref={faster}
          type="button"
          className="speed-step"
          aria-label={t("faster")}
          title={t("faster")}
          disabled={speed >= speedRange.max}
          onClick={() => step(1)}
        >
          <Plus aria-hidden="true" />
        </button>
      </div>
      <p role="status" className="sr-only">
        {spoken}
      </p>
      <Slider
        className="speed-slider"
        thumbAlignment="edge"
        min={speedRange.min * 100}
        max={speedRange.max * 100}
        step={speedRange.step * 100}
        value={percent}
        format={(value) => label(value / 100)}
        onValueChange={(value) => choose(value / 100)}
      >
        <SliderControl className="speed-slider-control">
          <SliderTrack className="speed-slider-track">
            <SliderIndicator className="speed-slider-fill" />
            <SliderThumb className="speed-slider-thumb" aria-labelledby={`${id}-speed`} />
          </SliderTrack>
        </SliderControl>
      </Slider>
      <ChoiceGroup
        className="speed-grid"
        aria-labelledby={`${id}-speed`}
        value={String(percent)}
        onChange={(value) => choose(Number(value) / 100)}
      >
        {quickSpeeds.map((quick) => (
          <Toggle key={quick} value={String(Math.round(quick * 100))}>
            {label(quick)}
          </Toggle>
        ))}
      </ChoiceGroup>
    </section>
  );
}

function ReciterRow({
  reciter,
  group,
  selected,
  source,
  onChoose,
}: {
  reciter: CatalogReciter;
  group: string;
  selected: boolean;
  source: ReturnType<typeof voiceSource>;
  onChoose(): void;
}) {
  const t = useTranslations("Audio");
  // A real radio, drawn by the row: arrow keys move the choice, and the voice changes with it.
  return (
    <label className="reciter-row display-row">
      <input type="radio" name={group} className="sr-only" checked={selected} onChange={onChoose} />
      <span className="min-w-0 flex-1 text-start">
        <ReciterTitle reciter={reciter} />
        <span className="block text-sm" data-source={source.kind}>
          {source.kind === "offline"
            ? t("offline")
            : source.kind === "downloading"
              ? t("percent", { percent: formatNumber(source.percent) })
              : t("streaming")}
        </span>
      </span>
      <span className="reciter-radio" aria-hidden="true" />
    </label>
  );
}

/**
 * A reciter in a list: the name, then what sets this recording apart from the others of the same voice (native
 * ReciterTitle.kt). The tag goes under a name that leaves it no room.
 */
export function ReciterTitle({ reciter }: { reciter: CatalogReciter }) {
  return (
    <span className="flex flex-wrap items-center gap-x-2 gap-y-0.5 font-medium">
      <span>{reciter.person}</span>
      {reciter.recording && <span className="recording-tag">{reciter.recording}</span>}
    </span>
  );
}

/** «ابحث عن قارئ»: any part of a name, with or without hamza and tashkeel, also in «التلاوات المحفوظة». */
export function ReciterSearch({ query, onQuery }: { query: string; onQuery(query: string): void }) {
  const t = useTranslations("Audio");
  const id = useId();
  return (
    <search className="relative">
      <label htmlFor={id} className="sr-only">
        {t("search")}
      </label>
      <Search
        aria-hidden="true"
        className="pointer-events-none absolute inset-y-0 start-3.5 my-auto size-4.5 text-muted-foreground"
      />
      <input
        id={id}
        // Not type="search": its clear control cannot be placed on the right side in a right-to-left page.
        type="text"
        inputMode="search"
        enterKeyHint="search"
        autoComplete="off"
        spellCheck={false}
        dir={typedDirection(query)}
        value={query}
        placeholder={t("searchHint")}
        className="reciter-search"
        onChange={(e) => onQuery(e.target.value)}
        onKeyDown={(e) => {
          // Escape empties the field first; a second one closes the sheet.
          if (e.key === "Escape" && query) {
            e.preventDefault();
            e.stopPropagation();
            onQuery("");
          }
        }}
      />
      {query && (
        <button
          type="button"
          className="icon-btn absolute inset-y-0 end-1 my-auto"
          aria-label={t("clearSearch")}
          title={t("clearSearch")}
          onClick={() => onQuery("")}
        >
          <X />
        </button>
      )}
    </search>
  );
}
