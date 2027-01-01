import { useTranslations } from "next-intl";
import { counted } from "@/lib/format";
import { programsOf, type RadioSection } from "@/lib/quran/radio";
import type { RadioState } from "./player";

/** What is in a section: how many stations, or what the others are, whose number tells nobody anything. */
export function useSectionNote() {
  const t = useTranslations("Radio");
  return (section: RadioSection) =>
    section === "tabari" || section === "channels" || section === "videos"
      ? t(`notes.${section}`)
      : t("stations", counted(programsOf(section).length));
}

/** The line under the name of what is heard: what matters most about it now. */
export function useHeardLine({ program, playing, loading, failure }: RadioState) {
  const t = useTranslations("Radio");
  if (failure) return t(`failed.${failure}`);
  if (loading) return t("connecting");
  return program.live && playing ? t("live", { detail: program.detail }) : program.detail;
}
