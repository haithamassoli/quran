/**
 * What the controls (chrome.tsx) take from the component library: the tooltips, the menu of the modes and the page
 * slider, 81 KB beside the 10 KB of the controls themselves. A phone held upright shows none of them before a tap, so
 * there the controls are drawn with the page, and these come once it is whole (preload.ts), or with the tap that asks
 * for them. When the controls were loaded in one piece with them, they shared a slow connection with the font of the
 * first page, and both came late.
 *
 * With a mouse the controls wait for all three, and in the rails of a wide window for the slider ([askAtOnce]): they
 * are never drawn in steps, and no button is replaced under a pointer.
 */
import { split } from "./split";
import { railsQuery } from "./window-shape";

export const loadTooltip = () => import("./tooltip").then((m) => m.Tooltip);
export const loadModeMenu = () => import("./mode-menu").then((m) => m.ModeMenu);
export const loadPageSlider = () => import("./page-slider-input").then((m) => m.PageSliderInput);

export const tooltip = split(loadTooltip);
export const modeMenu = split(loadModeMenu);
export const pageSlider = split(loadPageSlider);

/** Asks for what the controls show at once in this window; resolves without delay when that is nothing. */
export async function askAtOnce() {
  const mouse = matchMedia("(any-hover: hover)").matches;
  const rails = matchMedia(railsQuery).matches;
  await Promise.all([
    mouse && tooltip.ask(),
    mouse && modeMenu.ask(),
    (mouse || rails) && pageSlider.ask(),
  ]);
  return true;
}
