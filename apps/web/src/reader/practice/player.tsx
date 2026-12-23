import { Slider, SliderControl, SliderThumb, SliderTrack } from "@ui-sdk/react/slider";
import { Download, Pause, Play } from "lucide-react";
import { useTranslations } from "next-intl";
import { type CSSProperties, useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { localDay, saveFile } from "../save-file";
import type { Recording } from "./recorder";

/** «٠٣:٠٧», both parts two digits wide, so the row keeps its width as the recording plays. */
const clock = (seconds: number) =>
  [Math.floor(seconds / 60), Math.floor(seconds % 60)]
    .map((n) => (n < 10 ? formatNumber(0) : "") + formatNumber(n))
    .join(":");

/** The recording of the take just made: heard here, and gone with the review unless the reader saves it. */
export function TakePlayer({ recording: { file, seconds } }: { recording: Recording }) {
  const t = useTranslations("Practice");
  const audio = useRef<HTMLAudioElement>(null);
  const [url, setUrl] = useState<string>();
  const [playing, setPlaying] = useState(false);
  const [at, setAt] = useState(0);
  // The file may only learn its length once it has been read to the end; until then it is the one we measured.
  const [total, setTotal] = useState(seconds);
  // A download link does not say whether the file was written, only that the browser took it.
  const [saved, setSaved] = useState<"started" | "failed">();
  useEffect(() => {
    const url = URL.createObjectURL(file);
    setUrl(url);
    return () => URL.revokeObjectURL(url);
  }, [file]);
  return (
    <div className="rounded-2xl bg-card px-3 pt-1.5 pb-3">
      {/* biome-ignore lint/a11y/useMediaCaption: the reader's own voice, reciting words the review shows. */}
      <audio
        ref={audio}
        src={url}
        onPlay={() => setPlaying(true)}
        onPause={() => setPlaying(false)}
        onEnded={() => setAt(0)}
        onTimeUpdate={(e) => {
          if (!e.currentTarget.ended) setAt(e.currentTarget.currentTime);
        }}
        onDurationChange={({ currentTarget: { duration } }) => {
          if (Number.isFinite(duration) && duration > 0) setTotal(duration);
        }}
      />
      <div className="flex items-center gap-2">
        <button
          type="button"
          className="icon-btn tonal"
          aria-label={t(playing ? "pauseRecording" : "playRecording")}
          onClick={() => {
            if (playing) audio.current?.pause();
            else void audio.current?.play().catch(() => {});
          }}
        >
          {playing ? (
            <Pause fill="currentColor" aria-hidden />
          ) : (
            <Play fill="currentColor" aria-hidden />
          )}
        </button>
        <span className="text-sm tabular-nums" aria-hidden>
          {clock(at)}
        </span>
        <Slider
          className="page-slider"
          style={{ "--fraction": total > 0 ? Math.min(at / total, 1) : 0 } as CSSProperties}
          thumbAlignment="edge"
          min={0}
          max={total}
          step={1}
          value={Math.min(at, total)}
          format={(value) => t("recordingAt", { at: clock(value), total: clock(total) })}
          onValueChange={(value) => {
            setAt(value);
            if (audio.current) audio.current.currentTime = value;
          }}
        >
          <SliderControl className="page-slider-control">
            <SliderTrack className="page-slider-track">
              <SliderThumb className="page-slider-thumb" aria-label={t("recordingPosition")} />
            </SliderTrack>
          </SliderControl>
        </Slider>
        <span className="text-sm text-muted-foreground tabular-nums" aria-hidden>
          {clock(total)}
        </span>
        <button
          type="button"
          className="icon-btn"
          aria-label={t("saveRecording")}
          title={t("saveRecording")}
          onClick={() => {
            try {
              const extension = file.type === "audio/mp4" ? "m4a" : "webm";
              saveFile(file, `tasmee-${localDay(new Date())}.${extension}`);
              setSaved("started");
            } catch {
              setSaved("failed");
            }
          }}
        >
          <Download aria-hidden />
        </button>
      </div>
      <p role="status" className="px-1 text-sm text-muted-foreground">
        {t(
          saved === "started"
            ? "recordingDownload"
            : saved === "failed"
              ? "recordingFailed"
              : "recordingKept",
        )}
      </p>
    </div>
  );
}
