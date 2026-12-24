import { recall, remember } from "../settings";
import { createStore } from "../store";
import { type Focus, toFocus } from "./layout";

/** The rule the pages colour alone: one choice for every page on screen, the palette and the key. */
export const focusStore = createStore(toFocus(recall("reader-tajweed-focus")));

export function chooseFocus(focus: Focus) {
  remember("reader-tajweed-focus", focus);
  focusStore.update(focus);
}
