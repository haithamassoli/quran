/**
 * Loads what the reader is likely to open next, once the page they opened on is whole and the pages around it are here:
 * one thing after another, each when the browser has nothing else to do. A tap then opens it at once.
 *
 * First the messages of whatever opens over the page. They are for every reader: a deployment that changes a message
 * takes their file away, and a tab that was open meanwhile could open nothing more. The code is not for one whose
 * browser asks to save data, or whose connection is slow for the pages alone ([savesData]).
 *
 * The rest is large and for fewer readers: the memorization, «حفظي», «وردي», the listening screen. It comes when the
 * menu that leads to it opens ([ahead]).
 */
import { loadMessages } from "@/i18n/full";
import { modeMenu, pageSlider } from "./chrome-parts";
import { readData } from "./data";
import { loadMediaSession, loadPlayer } from "./features";
import { askedFirst, type Code } from "./opening";
import { pagesSettled, whenOpened } from "./pages";
import {
  AutoScrollBar,
  AyahSheet,
  DisplaySheet,
  IndexDrawer,
  ProgressCard,
  RecitationDock,
  SearchSheet,
  SettingsSheet,
  StudySheet,
  SurahInfo,
  TafsirPage,
  TafsirPicker,
} from "./parts";
import { mayHaveProgress } from "./progress/present";
import { usedVoice, voiceEngine } from "./voice-follow";

const next = [
  modeMenu.ask,
  pageSlider.ask,
  // The three are one file, and so are the next three.
  IndexDrawer.ask,
  SearchSheet.ask,
  AyahSheet.ask,
  SurahInfo.ask,
  // What it says: a card that opens with it does not grow under the finger.
  () => readData("texts/surahs"),
  StudySheet.ask,
  TafsirPage.ask,
  TafsirPicker.ask,
  AutoScrollBar.ask,
  DisplaySheet.ask,
  RecitationDock.ask,
  loadPlayer,
  loadMediaSession,
  SettingsSheet.ask,
  // With the Kotlin core: Settings then opens with the card whole, for who has something in it.
  () => (mayHaveProgress() ? ProgressCard.ask() : Promise.resolve()),
  // Heavier than all of these together, for a reader who has used it: the tap that starts it has to find it there
  // (voice-follow.tsx).
  () => (usedVoice() ? voiceEngine.ask() : Promise.resolve()),
];

/** Whether only what was asked for should be loaded: the browser saves data, or the connection is slow for a page alone. */
export function savesData() {
  const { connection } = navigator as Navigator & {
    connection?: { saveData?: boolean; effectiveType?: string };
  };
  return Boolean(connection?.saveData || connection?.effectiveType?.endsWith("2g"));
}

// Safari has no requestIdleCallback.
const idle = () =>
  new Promise<void>((resolve) => {
    if (typeof requestIdleCallback === "function") requestIdleCallback(() => resolve());
    else setTimeout(resolve, 200);
  });

let started = false;
export async function preload() {
  if (started) return;
  started = true;
  await whenOpened();
  for (const load of savesData() ? [loadMessages] : [loadMessages, ...next]) {
    // The pages the reader has turned to meanwhile go first, and what they have tapped.
    await pagesSettled();
    await askedFirst();
    await idle();
    await load().catch(() => {});
  }
}

/** Loads [parts] while the reader looks at the menu that leads to them, one after another. */
export async function ahead(parts: Code[]) {
  if (savesData()) return;
  for (const part of parts) {
    // The one that was chosen in the menu.
    await askedFirst();
    if (!part.current()) await part.ask().catch(() => {});
  }
}
