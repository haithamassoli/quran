/**
 * «الاستماع العشوائي» (native `listening/ListeningSheet.kt`, `Shuffles`): another surah in the same voice, the same
 * surah in another voice, or both, drawn at once and again after each surah. Choosing the running draw again draws
 * anew, and «بالترتيب» goes back to the order of the mushaf. The player draws (`Player.setShuffle`); this file names it.
 */
import { useTranslations } from "next-intl";
import { useSyncExternalStore } from "react";
import { Sheet } from "../sheet";
import { NamedChoice } from "./named-choice";
import { type Player, shuffles } from "./player";

export const shuffleNames = {
  surah: "shuffleSurah",
  reciter: "shuffleReciter",
  all: "shuffleAll",
  off: "shuffleOff",
} as const;
const shuffleNotes = {
  surah: "shuffleSurahNote",
  reciter: "shuffleReciterNote",
  all: "shuffleAllNote",
  off: "shuffleOffNote",
} as const;

export function ShuffleSheet({ player, onClose }: { player: Player; onClose: () => void }) {
  const t = useTranslations("ListeningUi");
  const { shuffle: chosen } = useSyncExternalStore(player.subscribe, player.snapshot);
  return (
    <Sheet title={t("shuffleTitle")} onClose={onClose}>
      <div className="flex flex-col gap-4 p-4">
        <p className="text-sm">{t("shuffleDetail")}</p>
        <div className="listen-choices">
          {shuffles.map((shuffle) => (
            <NamedChoice
              key={shuffle}
              label={t(shuffleNames[shuffle])}
              note={t(shuffleNotes[shuffle])}
              pressed={chosen === shuffle}
              onClick={() => {
                player.setShuffle(shuffle);
                onClose();
              }}
            />
          ))}
        </div>
      </div>
    </Sheet>
  );
}
