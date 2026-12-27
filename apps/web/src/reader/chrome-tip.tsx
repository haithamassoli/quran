import { createContext, type ReactElement, useContext } from "react";
import { tooltip } from "./chrome-parts";

/**
 * Which side the tooltips of a bar or a rail open on: away from the edge of the screen it stands at, so a tooltip
 * covers the page rather than the buttons beside its own.
 */
export const TipSide = createContext<"top" | "bottom" | "inline-start" | "inline-end">("top");

/**
 * Whether the tooltips of a bar hold back an opening for [reason] for now: its buttons moved under a pointer that
 * did not (chrome.tsx `BottomToolbar`).
 */
export const HushTips = createContext<(reason: string) => boolean>(() => false);

/**
 * The name of an icon button, shown in a tooltip when a mouse rests on it or the keyboard reaches it (tooltip.tsx). A
 * tap only presses the button, so a device without a mouse goes without the tooltips and their code (chrome-parts.ts):
 * the `aria-label` names the button there, as it does on every device before the tooltip takes over.
 */
export function Tip({
  label,
  describes,
  children,
}: {
  label: string;
  /** Says what the button does beside the name it has of its own, which it keeps. */
  describes?: boolean;
  children: ReactElement;
}) {
  const side = useContext(TipSide);
  const hushed = useContext(HushTips);
  const Tooltip = tooltip.current();
  if (!Tooltip) return children;
  return (
    <Tooltip label={label} describes={describes} side={side} hushed={hushed}>
      {children}
    </Tooltip>
  );
}
