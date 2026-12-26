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

/** The variables of the stylesheet, by the native shade each must equal. */
const shades = {
  accent: ["primary", "ring", "quotation", "mark-outline"],
  onAccent: ["primary-foreground"],
  accentContainer: ["primary-container", "accent", "mark-tonal"],
  onAccentContainer: ["on-primary-container", "accent-foreground", "mark-tonal-ink"],
  tertiary: ["tertiary"],
  tertiaryContainer: ["tertiary-container"],
  onTertiaryContainer: ["on-tertiary-container"],
  secondary: ["quran-tint"],
  selection: ["selection", "mark-selected"],
  text: ["foreground", "card-foreground", "popover-foreground", "secondary-foreground"],
  secondaryText: ["muted-foreground"],
  accessory: ["input"],
  separator: ["border"],
  paper: ["background"],
  card: ["card", "popover"],
  low: ["secondary"],
  high: ["slider"],
  bars: ["bars"],
  track: ["track"],
  section: ["section"],
  error: ["destructive"],
};

/** What is written beside and in the frames (`FrameInks`). */
const frameInks = {
  header: ["page-label", "gilt"],
  marker: ["marker-ink"],
  footer: ["page-number"],
};

// The palettes are written twice, and the native test alone holds them to their contrast (ThemeModeColorsTest).
it.each(["blue", "lapis", "purple", "pink", "red", "onyx", "turquoise"] as const)(
  "wears the native colours in %s",
  (style) => {
    for (const mode of ["light", "dark"] as const) {
      const night = mode === "dark" ? '[data-theme="dark"]' : "";
      const block = css.split(`:root${night}[data-ornaments="${style}"] {`)[1]?.split("}")[0];
      const name = `${style[0]?.toUpperCase()}${style.slice(1)}${night ? "Night" : "Day"}`;
      const shadesOf = kotlin.split(`private val ${name} =`)[1]?.split("\n    )")[0];
      const wanted = {
        ...shades,
        [night ? "bars" : "grouped"]: night ? ["bars", "muted"] : ["muted"],
      };
      for (const [shade, variables] of Object.entries(wanted)) {
        const colour = shadesOf?.match(new RegExp(`\\b${shade} = Color\\(0xFF(\\w{6})\\)`))?.[1];
        for (const variable of variables)
          expect(block, `${name}.${shade}`).toContain(` --${variable}: #${colour?.toLowerCase()};`);
      }
      expect(block).toContain(` --background: ${papers[style][mode]};`);
      const inks = kotlin
        .split(`OrnamentStyle.${style.toUpperCase()},`)[1]
        ?.split(`${mode === "dark" ? "night" : "day"} =`)[1];
      for (const [ink, variables] of Object.entries(frameInks)) {
        const colour = inks?.match(new RegExp(`\\b${ink} = Color\\(0xFF(\\w{6})\\)`))?.[1];
        // By night the number of an ayah is written in the page's own ink.
        const value = night && ink === "marker" ? "var(--foreground)" : `#${colour?.toLowerCase()}`;
        for (const variable of variables)
          expect(block, `${name} ${ink}`).toContain(` --${variable}: ${value};`);
      }
    }
  },
);

/** The variables of papers.css, by the native surface each must equal. */
const chosen = {
  white: {
    grouped: ["sheet", "slider"],
    fill: ["secondary", "muted", "section"],
    track: ["track"],
    separator: ["border", "edge"],
    accessory: ["input"],
  },
  black: {
    card: ["card"],
    high: ["popover", "slider"],
    fill: ["secondary", "muted"],
    separator: ["border", "edge", "track"],
  },
};

it.each(["neutral", "blue", "lapis", "purple", "pink", "red", "onyx", "turquoise"] as const)(
  "wears the native white and black in %s",
  (style) => {
    for (const background of ["white", "black"] as const) {
      const theme = background === "white" ? "light" : "dark";
      const ornaments = style === "neutral" ? "" : `[data-ornaments="${style}"]`;
      const selector = `:root[data-theme="${theme}"][data-background~="${background}"]${ornaments} {`;
      const block = backgroundCss.split(selector)[1]?.split("}")[0];
      const name = `${style}${background[0]?.toUpperCase()}${background.slice(1)}`;
      const values = surfaces.split(new RegExp(`\\b${name}\\b.* =`, "i"))[1]?.split("\n    )")[0];
      for (const [surface, variables] of Object.entries(chosen[background])) {
        const colour = values?.match(new RegExp(`\\b${surface} = Color\\(0xFF(\\w{6})\\)`))?.[1];
        for (const variable of variables)
          expect(block, `${name}.${surface}`).toContain(
            ` --${variable}: #${colour?.toLowerCase()};`,
          );
      }
    }
  },
);

/** The variables of the cream background, by the native token of the light theme each must equal. */
const cream = {
  quranBackground: ["background"],
  secondaryGroupedBackground: ["card", "popover"],
  groupedBackground: ["muted"],
  separator: ["border"],
  groupedAccessory: ["input"],
  quranSection: ["section"],
  quranBars: ["bars"],
  quranSecondaryBackground: ["slider"],
  sliderTrack: ["track"],
};

it("wears the native cream", () => {
  const block = backgroundCss.split('[data-background~="cream"] {')[1]?.split("}")[0];
  const light = native("Colors").split("LightAyahColors =")[1]?.split("\n    )")[0];
  for (const [token, variables] of Object.entries(cream)) {
    const colour = light?.match(new RegExp(`\\b${token} = Color\\(0xFF(\\w{6})\\)`))?.[1];
    for (const variable of variables)
      expect(block, token).toContain(` --${variable}: #${colour?.toLowerCase()};`);
  }
});

it("gives the browser's bar the colour of the chosen background", () => {
  for (const [background, paper] of Object.entries(backgroundPapers)) {
    const block = backgroundCss.split(`[data-background~="${background}"] {`)[1]?.split("}")[0];
    expect(block).toContain(` --background: ${paper};`);
  }
});

it("gives the default theme the native tertiary colours", () => {
  const css = readFileSync(
    new URL("../../../../../packages/ui/src/styles/theme.css", import.meta.url),
    "utf8",
  );
  const colors = native("Colors");
  for (const [theme, scheme] of [
    ["light", "lightColorScheme("],
    ["dark", "darkColorScheme("],
  ] as const) {
    const block = css.split(`[data-theme="${theme}"] {`)[1]?.split("}")[0];
    const shades = colors.split(scheme)[1]?.split("\n    )")[0];
    for (const [role, variable] of [
      ["tertiary", "tertiary"],
      ["tertiaryContainer", "tertiary-container"],
      ["onTertiaryContainer", "on-tertiary-container"],
    ]) {
      const colour = shades?.match(new RegExp(`\\b${role} = Color\\(0xFF(\\w{6})\\)`))?.[1];
      expect(block, `${theme} ${role}`).toContain(` --${variable}: #${colour?.toLowerCase()};`);
    }
  }
});
