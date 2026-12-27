/**
 * What Settings shows of the memorization, a split point of its own (features.ts): it brings the record of «حفظي», the
 * one of «وردي» and what the exercises left, with Zod and most of the Kotlin core, which the other sections do without.
 */
import { useTranslations } from "next-intl";
import { useMemorizedBook } from "./hifz/store";
import { Plans } from "./plans";
import { PracticeSettings } from "./practice/settings";
import type { Preferences } from "./settings";
import { Sheet } from "./sheet";
import { SimilarScope } from "./similar/scope";

type Leave = (way: "WIRD" | "HIFZ_PLAN") => void;

/** The section «الحفظ والورد»: the two plans, then the options of the memorization. */
export function MemorizationRows({ onLeave }: { onLeave: Leave }) {
  return (
    <>
      <Plans onWird={() => onLeave("WIRD")} onHifz={() => onLeave("HIFZ_PLAN")} />
      <PracticeSettings />
    </>
  );
}

/** Settings while memorization is on: this section alone. */
export function MemorizationSheet({ onClose, onLeave }: { onClose: () => void; onLeave: Leave }) {
  const t = useTranslations("Practice");
  return (
    <Sheet title={t("settings")} onClose={onClose}>
      <div className="settings settings-list">
        <MemorizationRows onLeave={onLeave} />
      </div>
    </Sheet>
  );
}

/** Under the switch of the lines under similar words, for a reader who memorized something. */
export function MemorizedScope({ preferences }: { preferences: Preferences }) {
  if (!useMemorizedBook()) return null;
  return (
    <div className="settles px-4 pb-3">
      <SimilarScope preferences={preferences} />
    </div>
  );
}
