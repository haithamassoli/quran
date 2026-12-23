/**
 * «السمة»: the colours of the mushaf's frames, the pack's own brown ones, or green or blue ones painted from
 * them (paint.ts). reader.css draws the frames from three custom properties; a painted theme sets them on <html>.
 */
import { useTheme } from "next-themes";
import { useEffect, useLayoutEffect, useState } from "react";
import { loadPaintedFrames } from "../features";

export const ornamentStyles = ["classic", "green", "blue"] as const;
export type Ornaments = (typeof ornamentStyles)[number];
export type PaintedOrnaments = Exclude<Ornaments, "classic">;

/** The stored choice; anything else, and nothing, is the pack's own frames. */
export const toOrnaments = (stored: string | null): Ornaments =>
  ornamentStyles.find((style) => style === stored) ?? "classic";

/** Puts the chosen frames, and the colours written beside and in them, on the page (reader.css `data-ornaments`). */
export function useOrnaments(style: Ornaments) {
  const night = useTheme().resolvedTheme === "dark";
  // Before the paint: a page drawn with the brown frames first would flash them.
  useLayoutEffect(() => {
    if (style === "classic") return;
    const root = document.documentElement;
    const names = { "--chapter": "surah", "--verse": "ayah", "--frame": "page" } as const;
    let current = true;
    root.dataset.ornaments = style;
    const clear = () => {
      delete root.dataset.ornaments;
      for (const name of Object.keys(names)) root.style.removeProperty(name);
    };
    loadPaintedFrames()
      .then((paintedFrame) =>
        Promise.all(
          Object.entries(names).map(async ([name, frame]) => {
            const url = await paintedFrame(style, frame, night);
            if (current) root.style.setProperty(name, `url("${url}")`);
          }),
        ),
      )
      // Without them the page keeps the pack's own frames, rather than none. A choice made since has its own.
      .catch(() => {
        if (!current) return;
        current = false;
        clear();
      });
    return () => {
      current = false;
      clear();
    };
  }, [style, night]);
}

/**
 * The surah's frame in [style] for the light page or the dark one ([night]), as a URL; `undefined` until it is
 * painted, `null` when it cannot be.
 */
export function useSurahFrame(style: Ornaments, night: boolean) {
  const [painted, setPainted] = useState<{
    style: Ornaments;
    night: boolean;
    url: string | null;
  }>();
  useEffect(() => {
    if (style === "classic") return;
    let current = true;
    paintedSurahFrame(style, night).then(
      (url) => current && setPainted({ style, night, url }),
      () => current && setPainted({ style, night, url: null }),
    );
    return () => {
      current = false;
    };
  }, [style, night]);
  if (style === "classic") return classicSurahFrame(night);
  return painted?.style === style && painted.night === night ? painted.url : undefined;
}

export const classicSurahFrame = (night: boolean) =>
  `/api/mushaf/ornaments/chapter_header${night ? "_night" : ""}.webp`;
export const paintedSurahFrame = (style: PaintedOrnaments, night: boolean) =>
  loadPaintedFrames().then((paintedFrame) => paintedFrame(style, "surah", night));
