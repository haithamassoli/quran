import { createLucideIcon } from "lucide-react";

/**
 * The index (the surah list), wherever the web app opens it: three lines of text, the last one short and ending at
 * the right, where an Arabic line starts. It is drawn for a right-to-left reader and never mirrored
 * (docs/internals/rtl.md). Android and iOS draw the same shape (`ic_index.xml`). Made with lucide's own factory, it
 * takes the props of a lucide icon (size, stroke, className, aria-*) and fits wherever a `LucideIcon` is expected.
 */
export const IndexIcon = createLucideIcon("index", [
  ["path", { d: "M4 6h16", key: "top" }],
  ["path", { d: "M4 12h16", key: "middle" }],
  ["path", { d: "M10 18h10", key: "short" }],
]);
