/**
 * Loads the code of what the reader is likely to open next, once the page they opened on is whole and the pages around
 * it are here: one thing after another, each when the browser has nothing else to do. A tap then opens it at once.
 * Not for a reader whose browser asks to save data.
 */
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
  const { connection } = navigator as Navigator & { connection?: { saveData?: boolean } };
  if (started || connection?.saveData) return;
  started = true;
  await whenOpened();
  for (const load of next) {
    // The pages the reader has turned to meanwhile go first.
    await pagesSettled();
    await idle();
    await load().catch(() => {});
  }
}
