/**
 * How the reader turns its pages, apart from React: which way a key goes, and how the turning pages group the 604
 * pages into views of one page or two facing pages (pager.tsx).
 */

/**
 * What a key does to the pages, in the reader's direction: the left arrow turns forward as the page is read from
 * the right, PageDown, Space and the down arrow go on, Shift with Space goes back, Home and End go to the ends.
 */
export function readingKey(e: Pick<KeyboardEvent, "key" | "shiftKey">) {
  switch (e.key) {
    case "ArrowLeft":
    case "ArrowDown":
    case "PageDown":
      return "next";
    case "ArrowRight":
    case "ArrowUp":
    case "PageUp":
      return "previous";
    case " ":
      return e.shiftKey ? "previous" : "next";
    case "Home":
      return "first";
    case "End":
      return "last";
    default:
      return undefined;
  }
}

/** The views of [step] pages each, from 0: the view that holds page [n], and the first page of view [view]. */
export const viewOf = (n: number, step: number) => Math.floor((n - 1) / step);
export const firstOf = (view: number, step: number) => view * step + 1;
