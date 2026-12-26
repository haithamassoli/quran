import { readFileSync } from "node:fs";
import { expect, it } from "vitest";
import { backgroundPapers, papers } from ".";

const css = readFileSync(new URL("themes.css", import.meta.url), "utf8");
const backgroundCss = readFileSync(new URL("papers.css", import.meta.url), "utf8");
const native = (file: string) =>
  readFileSync(
    new URL(
      `../../../../../shared/ui/src/commonMain/kotlin/designsystem/theme/${file}.kt`,
      import.meta.url,
    ),
    "utf8",
  );
const kotlin = native("OrnamentColors");
const surfaces = native("Surfaces");

/** What a stylesheet sets in the block that follows [selector]. */
const blockOf = (sheet: string, selector: string) => sheet.split(`${selector} {`)[1]?.split("}")[0];
/** The colour a native palette names [name], as a stylesheet writes it. */
const colourOf = (palette: string | undefined, name: string) =>
  `#${palette?.match(new RegExp(`\\b${name} = Color\\(0xFF(\\w{6})\\)`))?.[1]?.toLowerCase()}`;

/** The variables each theme sets, by the native shade each must equal. */
const shades = {
  primary: "accent",
  "primary-foreground": "onAccent",
  "primary-container": "accentContainer",
  "on-primary-container": "onAccentContainer",
  tertiary: "tertiary",
  "tertiary-container": "tertiaryContainer",
  "on-tertiary-container": "onTertiaryContainer",
  "quran-tint": "secondary",
  selection: "selection",
  foreground: "text",
  "muted-foreground": "secondaryText",
  input: "accessory",
  border: "separator",
  background: "paper",
  card: "card",
  secondary: "low",
  slider: "high",
  bars: "bars",
  track: "track",
  section: "section",
  destructive: "error",
};

/** What is written beside and in the frames (`FrameInks`). */
const frameInks = { "page-label": "header", "marker-ink": "marker", "page-number": "footer" };

/** The variables that take the colour of another, in every theme. */
const shared = {
  "card-foreground": "foreground",
  popover: "card",
  "popover-foreground": "foreground",
  "secondary-foreground": "foreground",
  accent: "primary-container",
  "accent-foreground": "on-primary-container",
  ring: "primary",
  gilt: "page-label",
  quotation: "primary",
  "mark-selected": "selection",
  "mark-outline": "primary",
  "mark-tonal": "primary-container",
  "mark-tonal-ink": "on-primary-container",
};

// The palettes are written twice, and the native test alone holds them to their contrast (ThemeModeColorsTest).
it.each(["blue", "lapis", "purple", "pink", "red", "onyx", "turquoise"] as const)(
  "wears the native colours in %s",
  (style) => {
    for (const mode of ["light", "dark"] as const) {
      const night = mode === "dark" ? '[data-theme="dark"]' : "";
      const block = blockOf(css, `:root${night}[data-ornaments="${style}"]`);
      const name = `${style[0]?.toUpperCase()}${style.slice(1)}${night ? "Night" : "Day"}`;
      const shadesOf = kotlin.split(`private val ${name} =`)[1]?.split("\n    )")[0];
      for (const [variable, shade] of Object.entries({
        ...shades,
        muted: night ? "bars" : "grouped",
      }))
        expect(block, `${name}.${shade}`).toContain(
          ` --${variable}: ${colourOf(shadesOf, shade)};`,
        );
      expect(block).toContain(` --background: ${papers[style][mode]};`);
      const inks = kotlin
        .split(`OrnamentStyle.${style.toUpperCase()},`)[1]
        ?.split(`${mode === "dark" ? "night" : "day"} =`)[1];
      for (const [variable, ink] of Object.entries(frameInks)) {
        // By night the number of an ayah is written in the page's own ink.
        const value = night && ink === "marker" ? "var(--foreground)" : colourOf(inks, ink);
        expect(block, `${name} ${ink}`).toContain(` --${variable}: ${value};`);
      }
      // Set here, one of these would no longer be the colour it shares.
      for (const variable of Object.keys(shared))
        expect(block, name).not.toContain(` --${variable}:`);
    }
  },
);

it("gives the roles that share a colour the same one in every theme", () => {
  const block = blockOf(css, ':root[data-ornaments]:not([data-ornaments="classic"])');
  for (const [variable, source] of Object.entries(shared))
    expect(block).toContain(` --${variable}: var(--${source});`);
});

/** The variables of papers.css, by the native surface each must equal, and those that take the colour of another. */
const chosen = {
  white: {
    surfaces: {
      sheet: "grouped",
      secondary: "fill",
      track: "track",
      border: "separator",
      input: "accessory",
    },
    shared: { slider: "sheet", muted: "secondary", section: "secondary", edge: "border" },
  },
  black: {
    surfaces: { card: "card", popover: "high", secondary: "fill", border: "separator" },
    shared: { slider: "popover", muted: "secondary", track: "border", edge: "border" },
  },
};

it.each(["neutral", "blue", "lapis", "purple", "pink", "red", "onyx", "turquoise"] as const)(
  "wears the native white and black in %s",
  (style) => {
    for (const background of ["white", "black"] as const) {
      const theme = background === "white" ? "light" : "dark";
      const ornaments = style === "neutral" ? "" : `[data-ornaments="${style}"]`;
      const block = blockOf(
        backgroundCss,
        `:root[data-theme="${theme}"][data-background~="${background}"]${ornaments}`,
      );
      const name = `${style}${background[0]?.toUpperCase()}${background.slice(1)}`;
      const values = surfaces.split(new RegExp(`\\b${name}\\b.* =`, "i"))[1]?.split("\n    )")[0];
      for (const [variable, surface] of Object.entries(chosen[background].surfaces))
        expect(block, `${name}.${surface}`).toContain(
          ` --${variable}: ${colourOf(values, surface)};`,
        );
      // Set by the background itself, for its blocks of every theme.
      for (const [variable, source] of Object.entries(chosen[background].shared))
        if (style === "neutral") expect(block, name).toContain(` --${variable}: var(--${source});`);
        else expect(block, name).not.toContain(` --${variable}:`);
    }
  },
);

/** The variables of the cream background, by the native token of the light theme each must equal. */
const cream = {
  background: "quranBackground",
  card: "secondaryGroupedBackground",
  popover: "secondaryGroupedBackground",
  muted: "groupedBackground",
  border: "separator",
  input: "groupedAccessory",
  section: "quranSection",
  bars: "quranBars",
  slider: "quranSecondaryBackground",
  track: "sliderTrack",
};

it("wears the native cream", () => {
  const block = blockOf(backgroundCss, '[data-background~="cream"]');
  const light = native("Colors").split("LightAyahColors =")[1]?.split("\n    )")[0];
  for (const [variable, token] of Object.entries(cream))
    expect(block, token).toContain(` --${variable}: ${colourOf(light, token)};`);
});

it("gives the browser's bar the colour of the chosen background", () => {
  for (const [background, paper] of Object.entries(backgroundPapers))
    expect(blockOf(backgroundCss, `[data-background~="${background}"]`)).toContain(
      ` --background: ${paper};`,
    );
});

it("gives the default theme the native tertiary colours", () => {
  const theme = readFileSync(
    new URL("../../../../../packages/ui/src/styles/theme.css", import.meta.url),
    "utf8",
  );
  const colors = native("Colors");
  for (const mode of ["light", "dark"] as const) {
    const block = blockOf(theme, `[data-theme="${mode}"]`);
    const scheme = colors.split(`${mode}ColorScheme(`)[1]?.split("\n    )")[0];
    for (const [variable, role] of [
      ["tertiary", "tertiary"],
      ["tertiary-container", "tertiaryContainer"],
      ["on-tertiary-container", "onTertiaryContainer"],
    ] as const)
      expect(block, `${mode} ${role}`).toContain(` --${variable}: ${colourOf(scheme, role)};`);
  }
});
