/**
 * One surah's download at the end of its row (native ListeningSurahDownload.kt): a single button, whose picture says
 * how far it is and which does the one thing left to do: download, stop or delete.
 */
import { Check, Download, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import type { SurahDownload } from "./saved";

/** What the download says under the surah's name; undefined when the row has something else to say. */
export function useDownloadNote(download: SurahDownload) {
  const t = useTranslations("Audio");
  switch (download.kind) {
    case "running":
      return {
        text: t("downloading", { percent: formatNumber(download.percent) }),
        tone: "accent" as const,
      };
    case "waiting":
      return { text: t("waiting"), tone: "accent" as const };
    case "missing":
      return download.failed ? { text: t("surahFailed"), tone: "error" as const } : undefined;
    default:
      return undefined;
  }
}

/** What pressing the button does, in words. */
function useAction(name: string, download: SurahDownload) {
  const t = useTranslations("Audio");
  if (download.kind === "saved") return t("surahRemove", { name });
  return t(download.kind === "missing" ? "surahDownload" : "surahCancel", { name });
}

/** One button through all its pictures, so the focus stays on it from the download to the tick. */
export function SurahDownloadButton({
  name,
  download,
  asking,
  onPress,
}: {
  name: string;
  download: SurahDownload;
  asking: boolean;
  onPress: () => void;
}) {
  const action = useAction(name, download);
  return (
    <button
      type="button"
      className="icon-btn listen-download"
      aria-label={action}
      aria-expanded={download.kind === "saved" ? asking : undefined}
      title={action}
      onClick={onPress}
    >
      <Picture download={download} />
    </button>
  );
}

/** The picture alone, for a row that is itself the button: it then says what a press does. */
export function SurahMark({ name, download }: { name: string; download: SurahDownload }) {
  const action = useAction(name, download);
  return (
    <span className="listen-download">
      <Picture download={download} />
      <span className="sr-only">{action}</span>
    </span>
  );
}

function Picture({ download }: { download: SurahDownload }) {
  if (download.kind === "missing") return <Download aria-hidden="true" />;
  if (download.kind === "saved")
    return (
      <span className="listen-kept">
        <Check aria-hidden="true" />
      </span>
    );
  const percent = download.kind === "running" ? download.percent : 0;
  return (
    <span className="listen-arriving">
      <svg viewBox="0 0 40 40" aria-hidden="true">
        <circle cx="20" cy="20" r="16" />
        {/* The round end of an empty line would still show as a dot. */}
        {percent > 0 && <path d={wave} pathLength={100} strokeDasharray={`${percent} 100`} />}
      </svg>
      <X aria-hidden="true" />
    </span>
  );
}

/** Material's wavy ring, clockwise from the top: a circle of radius 16 with nine shallow waves. */
const wave = Array.from({ length: 91 }, (_, step) => {
  const angle = (step * 4 * Math.PI) / 180;
  const radius = 16 + 1.1 * Math.sin(angle * 9);
  const x = 20 + radius * Math.sin(angle);
  const y = 20 - radius * Math.cos(angle);
  return `${step ? "L" : "M"}${x.toFixed(2)} ${y.toFixed(2)}`;
}).join("");
