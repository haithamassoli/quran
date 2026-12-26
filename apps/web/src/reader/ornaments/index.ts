/**
 * «السمة»: the green and the brown one are the colours of the mushaf's frames alone, green being the default; the
 * others colour the whole site with them (themes.css). So do the white, the cream and the black background
 * (papers.css). Both choices are named on <html> ([wearTheme]), where the stylesheets find them; reader.css draws the frames from three custom properties.
 * The server reads this file too (paint.ts), so no hook belongs here.
 */
export const ornamentStyles = [
  "green",
  "classic",
  "blue",
  "lapis",
  "purple",
  "pink",
  "red",
  "onyx",
  "turquoise",
] as const;
export type Ornaments = (typeof ornamentStyles)[number];
export type PaintedOrnaments = Exclude<Ornaments, "classic">;
export const paintedStyles: readonly PaintedOrnaments[] = [
  "green",
  "blue",
  "lapis",
  "purple",
  "pink",
  "red",
  "onyx",
  "turquoise",
];

/** Whether [style] gives the light page a colour of its own, which the cream background can replace; others are cream. */
export const coloursPage = (style: Ornaments) => papers[style].light !== papers.green.light;

/** The messages (`Reader`) that name them, for screen readers and for the search of the settings. */
export const ornamentNames = {
  green: "ornamentsGreen",
  classic: "ornamentsClassic",
  blue: "ornamentsBlue",
  lapis: "ornamentsLapis",
  purple: "ornamentsPurple",
  pink: "ornamentsPink",
  red: "ornamentsRed",
  onyx: "ornamentsOnyx",
  turquoise: "ornamentsTurquoise",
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
  lapis: { light: "#fff9f2", dark: "#141826" },
  purple: { light: "#fbf9ff", dark: "#1a191d" },
  pink: { light: "#fff8fa", dark: "#1d1819" },
  red: { light: "#fff9f6", dark: "#1d1816" },
  onyx: { light: "#fff9f2", dark: "#1a1816" },
  turquoise: { light: "#f4fbfa", dark: "#141a19" },
} as const satisfies Record<Ornaments, { light: string; dark: string }>;

/**
 * The backgrounds a reader can choose, each stored as `reader-<name>`: white or cream for the light theme, black for the
 * dark one. A light and a dark one may be on together, each waiting for its theme.
 */
export const backgrounds = ["white", "cream", "black"] as const;
export type Background = (typeof backgrounds)[number];

/** The mushaf's page on each background (`--background` in papers.css). */
export const backgroundPapers = {
  white: "#ffffff",
  cream: papers.green.light,
  black: "#010101",
} as const satisfies Record<Background, string>;

/**
 * Colours the site in [style], on the backgrounds that are [on]: names them on <html> (the defaults need no name) and
 * gives the browser's own bar the page's colour, which the server could only write for the default (`viewport` in
 * app/layout.tsx).
 */
export function wearTheme(style: Ornaments, on: Record<Background, boolean>) {
  const { dataset } = document.documentElement;
  if (style === defaultOrnaments) delete dataset.ornaments;
  else dataset.ornaments = style;
  const chosen = backgrounds.filter((background) => on[background]);
  if (chosen.length) dataset.background = chosen.join(" ");
  else delete dataset.background;
  const light = chosen.find((background) => background !== "black");
  const paper = {
    light: light ? backgroundPapers[light] : papers[style].light,
    dark: on.black ? backgroundPapers.black : papers[style].dark,
  };
  for (const bar of document.querySelectorAll<HTMLMetaElement>('meta[name="theme-color"]'))
    bar.content = paper[bar.media.includes("dark") ? "dark" : "light"];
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
