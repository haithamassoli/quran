import { ChevronsUpDown, Pause, Play } from "lucide-react";
import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import { VoiceArrow } from "./ayah";
import type { Browsing } from "./ayah-scroll";
import { heardVoice, type Player, progressOf, type RecitationState } from "./player";

/**
 * What is left of the controls of a phone while the reader looks through the ayahs: play, and where the voice is. The
 * rest of it is the way back to the recited ayah, and to the controls with it (native `ListeningBrowseBar.kt`).
 */
export function BrowseBar({
  player,
  state,
  browsing,
  comeBack,
}: {
  player: Player;
  state: RecitationState;
  browsing: Browsing;
  comeBack: () => void;
}) {
  const t = useTranslations("ListeningUi");
  const l = useTranslations("Listening");
  const n = useTranslations("Recitation");
  const e = useTranslations("Excerpts");
  const active = state.phase === "playing" || state.phase === "loading";
  const failed = state.phase === "error";
  const label = active ? l("pause") : failed ? t("retry") : l("play");
  const excerpt = state.excerpt?.info;
  const ayah = formatNumber(state.ayah);
  const { away, above } = browsing;
  return (
    <div className="listen-browse">
      <button
        type="button"
        className="listen-browse-play"
        aria-label={label}
        title={label}
        onClick={active ? player.pause : player.play}
      >
        {active ? <Pause fill="currentColor" /> : <Play fill="currentColor" />}
      </button>
      <button type="button" className="listen-browse-place" onClick={comeBack}>
        <span className="min-w-0 flex-1 text-start">
          <strong className="block truncate">
            {excerpt
              ? e("position", { ayah, last: formatNumber(excerpt.last) })
              : l("position", {
                  ayah,
                  count: formatNumber(progressOf(state, player.catalog).count),
                })}
          </strong>
          <span className="block truncate" data-accent={away || failed || undefined}>
            {failed ? t("audioFailed") : away ? n("return") : heardVoice(state)?.name}
          </span>
        </span>
        {away ? (
          <VoiceArrow above={above} />
        ) : (
          <>
            <span className="sr-only">{t("controls")}</span>
            <ChevronsUpDown className="size-5 shrink-0" aria-hidden="true" />
          </>
        )}
      </button>
    </div>
  );
}
