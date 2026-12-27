import { useTranslations } from "next-intl";
import type { ReactNode } from "react";
import { counted } from "@/lib/format";
import type { CatalogReciter } from "@/lib/quran";
import { isComplete } from "./reciters";

/**
 * Who recites, in a list: the name, then what sets this recording apart from the others of the same voice (native
 * ReciterTitle.kt), then what else is to be said of it. The tags go under a name that leaves them no room.
 */
export function VoiceTitle({
  voice,
  children,
}: {
  voice: { person: string; recording: string | undefined };
  children?: ReactNode;
}) {
  return (
    <span className="flex flex-wrap items-center gap-x-2 gap-y-0.5 font-medium">
      <span>{voice.person}</span>
      {voice.recording && <span className="recording-tag">{voice.recording}</span>}
      {children}
    </span>
  );
}

/** A reciter's, with how many surahs there are of a voice that does not have them all: «٨٠ سورة». */
export function ReciterTitle({ reciter }: { reciter: CatalogReciter }) {
  const t = useTranslations("Audio");
  return (
    <VoiceTitle voice={reciter}>
      {!isComplete(reciter) && (
        <span className="recording-tag">{t("surahCount", counted(reciter.surahs.length))}</span>
      )}
    </VoiceTitle>
  );
}
