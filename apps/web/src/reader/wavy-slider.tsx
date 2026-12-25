import { Slider, SliderControl, SliderThumb, SliderTrack } from "@ui-sdk/react/slider";
import type { ComponentProps, CSSProperties } from "react";
import "./wavy-slider.css";

/**
 * The slider of a voice: the ayahs of the listening screen, the recording of a take. What was heard waves while the
 * voice is heard ([waving]) and lies flat while it rests, is dragged, or the reader asked for less motion. The native
 * `designsystem/components/WavySliderTrack.kt`.
 *
 * @param fraction where the thumb stands, from the start side.
 * @param label the name of the thumb.
 */
export function WavySlider({
  fraction,
  waving,
  label,
  className = "",
  ...slider
}: Omit<
  ComponentProps<typeof Slider<number>>,
  "className" | "style" | "children" | "thumbAlignment"
> & {
  fraction: number;
  waving: boolean;
  label: string;
  className?: string;
}) {
  return (
    <Slider
      {...slider}
      className={`wavy-slider ${className}`}
      style={{ "--fraction": fraction } as CSSProperties}
      data-waving={waving || undefined}
      thumbAlignment="edge"
    >
      <SliderControl className="wavy-control">
        <SliderTrack className="wavy-rail">
          <span className="wavy-heard" aria-hidden="true" />
          <span className="wavy-rest" aria-hidden="true" />
          <SliderThumb className="wavy-knob" aria-label={label} />
        </SliderTrack>
      </SliderControl>
    </Slider>
  );
}
