import {
  Slider,
  SliderControl,
  SliderIndicator,
  SliderThumb,
  SliderTrack,
} from "@ui-sdk/react/slider";
import { Toggle } from "@ui-sdk/react/toggle";
import { Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { type RefObject, useLayoutEffect, useRef, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { ChoiceGroup } from "../choice-group";
import { Sheet } from "../sheet";
import { type Player, quickSpeeds, recitationSpeed, speedRange } from "./player";
import "./speed-sheet.css";

/**
 * «سرعة التلاوة» (native ListeningSpeed.kt), from the listening screen and from the dock over the mushaf. No choice
 * closes it: the voice answers at once and the reader goes on until it sounds right.
 */
export function SpeedSheet({ player, onClose }: { player: Player; onClose(): void }) {
  const t = useTranslations("Audio");
  const { speed } = useSyncExternalStore(player.subscribe, player.snapshot, player.snapshot);
  return (
    <Sheet title={t("speed")} onClose={onClose}>
      <div className="p-4">
        <SpeedPicker speed={speed} onSpeed={(next) => player.setSpeed(next)} />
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
    <section className="grid gap-3" aria-label={t("speed")}>
      <p className="text-muted-foreground text-sm">{t("speedHint")}</p>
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
            <SliderThumb className="speed-slider-thumb" aria-label={t("speed")} />
          </SliderTrack>
        </SliderControl>
      </Slider>
      <ChoiceGroup
        className="speed-grid"
        aria-label={t("speed")}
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
