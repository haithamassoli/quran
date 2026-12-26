/**
 * Loads what the reader is likely to open next, once the page they opened on is whole and the pages around it are here:
 * one thing after another, each when the browser has nothing else to do. A tap then opens it at once.
 *
 * First the messages of whatever opens over the page. They are for a reader whose browser asks to save data too: a
 * deployment that changes a message takes their file away, and a tab that was open meanwhile could open nothing more.
 * The code is not for that reader.
 */
import { loadMessages } from "@/i18n/full";
import { modeMenu, pageSlider } from "./chrome-parts";
import { pagesSettled, whenOpened } from "./pages";

const next = [modeMenu.ask, pageSlider.ask];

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
  const { connection } = navigator as Navigator & { connection?: { saveData?: boolean } };
  for (const load of connection?.saveData ? [loadMessages] : [loadMessages, ...next]) {
    // The pages the reader has turned to meanwhile go first.
    await pagesSettled();
    await idle();
    await load().catch(() => {});
  }
}
