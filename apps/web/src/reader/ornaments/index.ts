/**
 * «السمة»: the green and the brown one are the colours of the mushaf's frames alone, green being the default; the
 * others colour the whole site with them (themes.css). The choice is named on <html> ([wearOrnaments]), where the
 * stylesheets find it; reader.css draws the frames from three custom properties.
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

/** Whether [style] colours the whole site, the mushaf's page included; the others keep the cream one. */
export const coloursSite = (style: Ornaments) => style !== "green" && style !== "classic";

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

/** The mushaf's page in each theme (`--background`), where no stylesheet reaches: a shared picture, the browser's bar. */
export const papers = {
  green: { light: "#fff9f2", dark: "#19191b" },
  classic: { light: "#fff9f2", dark: "#19191b" },
  blue: { light: "#f6fafe", dark: "#16191d" },
  purple: { light: "#fbf9ff", dark: "#1a191d" },
  pink: { light: "#fff8fa", dark: "#1d1819" },
  red: { light: "#fff9f6", dark: "#1d1816" },
} as const satisfies Record<Ornaments, { light: string; dark: string }>;

/**
 * Colours the page in [style]: names it on <html> (the default needs no name) and gives the browser's own bar the
 * page's colour, which the server could only write for the default (`viewport` in app/layout.tsx).
 */
export function wearOrnaments(style: Ornaments) {
  const { dataset } = document.documentElement;
  if (style === defaultOrnaments) delete dataset.ornaments;
  else dataset.ornaments = style;
  for (const bar of document.querySelectorAll<HTMLMetaElement>('meta[name="theme-color"]'))
    bar.content = papers[style][bar.media.includes("dark") ? "dark" : "light"];
}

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
