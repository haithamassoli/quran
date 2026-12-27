/**
 * The surah dial (native `listening/SurahDial.kt`): the gold needle stays in the middle while the stations, the surahs
 * the voice has, move under it. Browsing never interrupts the recitation; tapping a station plays it, and the dial
 * follows the recitation when it moves on to the next surah (strip.ts).
 *
 * A screen reader hears one choice, each station an option and the one that plays selected. With a keyboard, Tab lands
 * on the station that plays, the arrows browse and Enter or Space plays the focused one.
 */
import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import type { Catalog } from "../types";
import { useStrip } from "./strip";

export function Dial({
  surahs,
  current,
  tune,
}: {
  surahs: Catalog["surahs"];
  current: number;
  tune: (surah: number) => void;
}) {
  const t = useTranslations("Listening");
  const { ref, browse } = useStrip(surahs.findIndex(({ surah }) => surah === current));
  return (
    <div className="listen-dial">
      <div ref={ref} role="radiogroup" aria-label={t("stations")}>
        {surahs.map(({ surah, name }, i) => (
          // A native radio would play a surah at every arrow key: browsing the dial must never change the audio, so
          // the stations are buttons that say they are options and which one plays.
          // biome-ignore lint/a11y/useSemanticElements: see above.
          <button
            type="button"
            role="radio"
            key={surah}
            aria-checked={current === surah}
            tabIndex={current === surah ? 0 : -1}
            onKeyDown={(e) => browse(e, i)}
            onClick={(e) => {
              e.currentTarget.scrollIntoView({ block: "nearest", inline: "center" });
              tune(surah);
            }}
          >
            <span className="listen-ticks" aria-hidden="true" />
            <span className="listen-station">{name}</span>
            <span className="listen-number">{formatNumber(surah)}</span>
          </button>
        ))}
      </div>
    </div>
  );
}
