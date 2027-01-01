/**
 * What the reader draws with code of its own: the sheets, the modes beside the mushaf and the bars of what runs over the
 * page. The code comes when one of them opens, or before (preload.ts).
 *
 * Not through `next/dynamic`, with which React held the whole reader back for the code: from the tap until it came
 * nothing showed and no other tap did anything, and code that did not come put an error page in the reader's place.
 * Here whoever opens a part asks for its code first and leaves the reader as it is meanwhile (opening.ts). A part that is
 * drawn without its code, the mode the last visit left for one, stands empty or as a loading line and asks for it
 * until it comes.
 */
import type { ComponentType } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import {
  loadAccount,
  loadAutoScrollBar,
  loadAyahSheet,
  loadBackupRows,
  loadDisplaySheet,
  loadDownloadOffer,
  loadHifz,
  loadIndexDrawer,
  loadListening,
  loadMemorizationRows,
  loadMemorizationSheet,
  loadMemorizedScope,
  loadNews,
  loadPractice,
  loadProgressCard,
  loadProgressScreen,
  loadRadio,
  loadRecitationDock,
  loadReminderRows,
  loadSearchSheet,
  loadSettingsSheet,
  loadSharePage,
  loadSimilarSheet,
  loadStudySheet,
  loadSurahInfo,
  loadTafsirPage,
  loadTafsirPicker,
  loadTajweedKey,
  loadTextMushaf,
  loadTour,
  loadWirdSheet,
} from "./features";
import { split, useSplit } from "./split";

/** In the place of a mode, or of a section of Settings, which would leave its place empty. */
function Loading() {
  const t = useFirstTranslations("Reader");
  return (
    <p role="status" className="m-auto p-6">
      {t("coming")}
    </p>
  );
}

function part<Props extends object>(
  load: () => Promise<ComponentType<Props>>,
  Waiting: ComponentType = () => null,
) {
  const code = split(load);
  function Part(props: Props) {
    const Code = useSplit(code);
    return Code ? <Code {...props} /> : <Waiting />;
  }
  return Object.assign(Part, code);
}

export const IndexDrawer = part(loadIndexDrawer);
export const SearchSheet = part(loadSearchSheet);
export const AyahSheet = part(loadAyahSheet);
export const SurahInfo = part(loadSurahInfo);
export const StudySheet = part(loadStudySheet);
export const TafsirPicker = part(loadTafsirPicker);
export const TajweedKey = part(loadTajweedKey);
export const DisplaySheet = part(loadDisplaySheet);
export const SettingsSheet = part(loadSettingsSheet);
export const MemorizationSheet = part(loadMemorizationSheet);
export const SharePage = part(loadSharePage);
export const SimilarSheet = part(loadSimilarSheet);
export const Hifz = part(loadHifz);
export const WirdSheet = part(loadWirdSheet);
export const ProgressScreen = part(loadProgressScreen);
export const DownloadOffer = part(loadDownloadOffer);
export const Tour = part(loadTour);
export const News = part(loadNews);

export const TafsirPage = part(loadTafsirPage, Loading);
export const TextMushaf = part(loadTextMushaf, Loading);
export const Practice = part(loadPractice, Loading);
export const Listening = part(loadListening, Loading);
export const Radio = part(loadRadio);

export const RecitationDock = part(loadRecitationDock);
export const AutoScrollBar = part(loadAutoScrollBar);

// The sections of Settings with code of their own, and a choice that one of the others has for some readers.
export const AccountSection = part(() => loadAccount().then((m) => m.AccountSection), Loading);
export const MemorizationRows = part(loadMemorizationRows, Loading);
export const ReminderRows = part(loadReminderRows, Loading);
export const BackupRows = part(loadBackupRows, Loading);
export const MemorizedScope = part(loadMemorizedScope);
// Settings keeps its place meanwhile (progress/progress.css).
export const ProgressCard = part(loadProgressCard);
