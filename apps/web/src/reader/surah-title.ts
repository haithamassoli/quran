/**
 * «سورة …» as the mushaf's headers write it, a glyph for each surah in the pack's title font: on the cover of a
 * recitation (listening/artwork.tsx) and on the card of a surah (surah-info.tsx).
 */
import { useEffect, useState } from "react";
import type { Catalog } from "./types";
import "./surah-title.css";

/** The font-face of surah-title.css for the pack's `quran_titles.ttf`. */
export const titleFont = "QuranTitles";

/** How a surah is named in large: the calligraphic glyph of the title font, or the plain name in bold. */
export interface SurahTitle {
  text: string;
  calligraphy: boolean;
}

export function titleGlyph(catalog: Catalog, surah: number) {
  const code = catalog.surahs[surah - 1]?.title;
  return code ? String.fromCodePoint(code) : undefined;
}

function plainTitle(catalog: Catalog, surah: number): SurahTitle {
  return { text: catalog.surahs[surah - 1]?.name ?? "", calligraphy: false };
}

/** The title once its font is ready, so a glyph is never drawn as an empty box. */
export async function loadTitle(catalog: Catalog, surah: number): Promise<SurahTitle> {
  const glyph = titleGlyph(catalog, surah);
  if (!glyph || !document.fonts) return plainTitle(catalog, surah);
  try {
    const faces = await document.fonts.load(`20px ${titleFont}`, glyph);
    if (faces.length > 0) return { text: glyph, calligraphy: true };
  } catch {
    // The font could not load (offline before it was cached): the plain name says the same.
  }
  return plainTitle(catalog, surah);
}

/** The title as far as the font already allows, without waiting. */
function readyTitle(catalog: Catalog, surah: number): SurahTitle {
  const glyph = titleGlyph(catalog, surah);
  const ready = glyph && document.fonts?.check(`20px ${titleFont}`, glyph);
  return ready ? { text: glyph, calligraphy: true } : plainTitle(catalog, surah);
}

/** Whether [loadTitle] would have to wait for the title font, 229 KB. */
export function titleWaits(catalog: Catalog, surah: number): boolean {
  return (
    !!document.fonts && !!titleGlyph(catalog, surah) && !readyTitle(catalog, surah).calligraphy
  );
}

/** The title of [surah], the plain name first when the title font is not loaded yet. */
export function useSurahTitle(catalog: Catalog, surah: number): SurahTitle {
  const [loaded, setLoaded] = useState<{ surah: number; title: SurahTitle }>();
  useEffect(() => {
    let current = true;
    void loadTitle(catalog, surah).then((title) => {
      if (current) setLoaded({ surah, title });
    });
    return () => {
      current = false;
    };
  }, [catalog, surah]);
  // Never the previous surah's title over the new number and colours while the new one loads.
  return loaded?.surah === surah ? loaded.title : readyTitle(catalog, surah);
}
