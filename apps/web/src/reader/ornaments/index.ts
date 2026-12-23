/**
 * «السمة»: the colours of the mushaf's frames, the pack's own brown ones or the green ones painted from them
 * (paint.ts). reader.css draws the frames from three custom properties; the green theme sets them on <html>.
 */
import { useTheme } from "next-themes";
import { useEffect, useLayoutEffect, useState } from "react";
import { loadGreenFrames } from "../features";

export const ornamentStyles = ["classic", "green"] as const;
export type Ornaments = (typeof ornamentStyles)[number];

/** The stored choice; anything else, and nothing, is the pack's own frames. */
export const toOrnaments = (stored: string | null): Ornaments =>
  stored === "green" ? "green" : "classic";

/** Puts the chosen frames, and the colours written beside and in them, on the page (reader.css `data-ornaments`). */
export function useOrnaments(style: Ornaments) {
  const night = useTheme().resolvedTheme === "dark";
  // Before the paint: a page drawn with the brown frames first would flash them.
  useLayoutEffect(() => {
    if (style !== "green") return;
    const root = document.documentElement;
    const names = { "--chapter": "surah", "--verse": "ayah", "--frame": "page" } as const;
    let current = true;
    root.dataset.ornaments = "green";
    const clear = () => {
      delete root.dataset.ornaments;
      for (const name of Object.keys(names)) root.style.removeProperty(name);
    };
    loadGreenFrames()
      .then((greenFrame) =>
        Promise.all(
          Object.entries(names).map(async ([name, frame]) => {
            const url = await greenFrame(frame, night);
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
  const [green, setGreen] = useState<{ night: boolean; url: string | null }>();
  useEffect(() => {
    if (style !== "green") return;
    let current = true;
    greenSurahFrame(night).then(
      (url) => current && setGreen({ night, url }),
      () => current && setGreen({ night, url: null }),
    );
    return () => {
      current = false;
    };
  }, [style, night]);
  if (style === "classic") return classicSurahFrame(night);
  return green?.night === night ? green.url : undefined;
}

export const classicSurahFrame = (night: boolean) =>
  `/api/mushaf/ornaments/chapter_header${night ? "_night" : ""}.webp`;
export const greenSurahFrame = (night: boolean) =>
  loadGreenFrames().then((greenFrame) => greenFrame("surah", night));
