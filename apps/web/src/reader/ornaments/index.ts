/**
 * «السمة»: the colours of the mushaf's frames. The green ones are the default; the reader may choose the pack's own
 * brown ones, or another colour. reader.css draws the frames from three custom properties, by the choice named on <html>.
 * The server reads this file too (paint.ts), so no hook belongs here.
 */
export const ornamentStyles = ["green", "classic", "blue", "purple", "pink", "red"] as const;
export type Ornaments = (typeof ornamentStyles)[number];
export type PaintedOrnaments = Exclude<Ornaments, "classic">;
export const paintedStyles: readonly PaintedOrnaments[] = [
  "green",
  "blue",
  "purple",
  "pink",
  "red",
];

/** The messages (`Reader`) that name them, for screen readers and for the search of the settings. */
export const ornamentNames = {
  green: "ornamentsGreen",
  classic: "ornamentsClassic",
  blue: "ornamentsBlue",
  purple: "ornamentsPurple",
  pink: "ornamentsPink",
  red: "ornamentsRed",
} as const satisfies Record<Ornaments, string>;

/** As Android and iOS have it (shared/data `OrnamentStyle.Default`), and as reader.css and boot.tsx draw it. */
export const defaultOrnaments: Ornaments = "green";

/** The stored choice; anything else, and nothing, is the default. */
export const toOrnaments = (stored: string | null): Ornaments =>
  ornamentStyles.find((style) => style === stored) ?? defaultOrnaments;

/**
 * The painted frames reader.css draws, by their names under `/api/mushaf/frames/<style>/`, each with the day file of
 * the pack it is painted from, by night too: its colours are the only ones the core knows how to repaint.
 */
export const frameFiles = {
  "surah.webp": { frame: "surah", night: false, day: "chapter_header.webp" },
  "surah_night.webp": { frame: "surah", night: true, day: "chapter_header.webp" },
  "ayah.webp": { frame: "ayah", night: false, day: "verse_marker.png" },
  "ayah_night.webp": { frame: "ayah", night: true, day: "verse_marker.png" },
  "page.webp": { frame: "page", night: false, day: "page_marker.png" },
  "page_night.webp": { frame: "page", night: true, day: "page_marker.png" },
} as const;

/** The surah's frame in [style] for the light page or the dark one ([night]). */
export function surahFrame(style: Ornaments, night: boolean) {
  const suffix = night ? "_night" : "";
  return style === "classic"
    ? `/api/mushaf/ornaments/chapter_header${suffix}.webp`
    : `/api/mushaf/frames/${style}/surah${suffix}.webp`;
}
