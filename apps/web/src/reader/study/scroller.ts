/** The nearest element that scrolls [element] vertically: the reader's text area, a pane of two, a sheet's body. */
export function scrollerOf(element: Element) {
  for (let node = element.parentElement; node; node = node.parentElement) {
    const { overflowY } = getComputedStyle(node);
    if (overflowY === "auto" || overflowY === "scroll") return node;
  }
  return null;
}
