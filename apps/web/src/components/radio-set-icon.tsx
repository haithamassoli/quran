import { createLucideIcon } from "lucide-react";

/**
 * A radio set with its aerial, the door to «الإذاعة». Android and iOS draw the same shape (`ic_radio_set.xml`). Made
 * with lucide's own factory, as [IndexIcon].
 */
export const RadioSetIcon = createLucideIcon("radio-set", [
  ["path", { d: "M7 8.5 17.5 3.5", key: "aerial" }],
  ["rect", { x: "3", y: "8.5", width: "18", height: "12", rx: "3.5", key: "case" }],
  ["circle", { cx: "8.6", cy: "14.5", r: "2.4", key: "speaker" }],
  ["path", { d: "M14.5 12.8h3M14.5 16.2h3", key: "keys" }],
]);
