import { recall, remember } from "./settings";

export const pageKey = "reader-page";
/** When the reader came to that page: of two devices the sync keeps the later place (src/account/spaces.ts). */
export const pageTimeKey = "reader-page-at";

/** The page this tab was opened on, or last came to; the stored one may be of another tab or another device by now. */
let here = "";

/** The page the last visit was left on, to open again; the first one where there was no visit. */
export function leftPage() {
  here = recall(pageKey) || "1";
  return Number(here);
}

/**
 * Keeps the page to open next time. Opening the reader on the page it was left on, or on the first one in a new browser,
 * is not a new place: its time would outdo the place the reader has reached on another device since.
 */
export function rememberPage(page: number) {
  if (here === String(page)) return;
  here = String(page);
  remember(pageKey, String(page));
  remember(pageTimeKey, String(Date.now()));
  window.dispatchEvent(new Event(pageKey));
}
