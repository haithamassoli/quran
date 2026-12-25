import { Download, Pause, Play } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { localDay, saveFile } from "../save-file";
import { WavySlider } from "../wavy-slider";
import type { Recording } from "./recorder";

/** «٠٣:٠٧», both parts two digits wide, so the row keeps its width as the recording plays. */
const clock = (seconds: number) =>
  [Math.floor(seconds / 60), Math.floor(seconds % 60)]
    .map((n) => (n < 10 ? formatNumber(0) : "") + formatNumber(n))
    .join(":");

/**
 * The recording of the take just made: heard here, and gone with the review unless the reader saves it.
 *
 * @param quiet silent while the review asks whether to delete it.
 * @param onSaved the reader has a copy of their own.
 */
export function TakePlayer({
  recording: { file, seconds },
  quiet,
  onSaved,
}: {
  recording: Recording;
  quiet: boolean;
  onSaved: () => void;
}) {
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
  useEffect(() => {
    if (quiet) audio.current?.pause();
  }, [quiet]);
  return (
    <section className="take-player">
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
      <div className="flex items-center gap-4">
        <button
          type="button"
          className="take-play"
          data-playing={playing || undefined}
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
        <div className="min-w-0 flex-1">
          <WavySlider
            fraction={total > 0 ? Math.min(at / total, 1) : 0}
            waving={playing}
            label={t("recordingPosition")}
            min={0}
            max={total}
            step={1}
            value={Math.min(at, total)}
            format={(value) => t("recordingAt", { at: clock(value), total: clock(total) })}
            onValueChange={(value) => {
              setAt(value);
              if (audio.current) audio.current.currentTime = value;
            }}
          />
          {/* The slider says both times already. */}
          <div className="flex justify-between text-sm font-medium tabular-nums" aria-hidden>
            <span>{clock(at)}</span>
            <span>{clock(total)}</span>
          </div>
        </div>
      </div>
      <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
        <p role="status" className="min-w-[min(10rem,100%)] flex-1 text-sm text-muted-foreground">
          {t(
            saved === "started"
              ? "recordingDownload"
              : saved === "failed"
                ? "recordingFailed"
                : "recordingKept",
          )}
        </p>
        <button
          type="button"
          className="pill tonal max-w-full"
          onClick={() => {
            try {
              const extension = file.type === "audio/mp4" ? "m4a" : "webm";
              saveFile(file, `tasmee-${localDay(new Date())}.${extension}`);
              setSaved("started");
              onSaved();
            } catch {
              setSaved("failed");
            }
          }}
        >
          <Download aria-hidden />
          {t("saveRecording")}
        </button>
      </div>
    </section>
  );
}
