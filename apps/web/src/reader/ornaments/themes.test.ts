import { readFileSync } from "node:fs";
import { expect, it } from "vitest";
import { papers } from ".";

const css = readFileSync(new URL("themes.css", import.meta.url), "utf8");
const kotlin = readFileSync(
  new URL(
    "../../../../../shared/ui/src/commonMain/kotlin/designsystem/theme/OrnamentColors.kt",
    import.meta.url,
  ),
  "utf8",
);

/** The variables of the stylesheet, by the native shade each must equal. */
const shades = {
  accent: ["primary", "ring", "quotation", "mark-outline"],
  onAccent: ["primary-foreground"],
  accentContainer: ["primary-container", "accent", "mark-tonal"],
  onAccentContainer: ["on-primary-container", "accent-foreground", "mark-tonal-ink"],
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
it.each(["blue", "purple", "pink", "red"] as const)("wears the native colours in %s", (style) => {
  for (const mode of ["light", "dark"] as const) {
    const night = mode === "dark" ? '[data-theme="dark"]' : "";
    const block = css.split(`:root${night}[data-ornaments="${style}"] {`)[1]?.split("}")[0];
    const name = `${style[0]?.toUpperCase()}${style.slice(1)}${night ? "Night" : "Day"}`;
    const native = kotlin.split(`private val ${name} =`)[1]?.split("\n    )")[0];
    const wanted = {
      ...shades,
      [night ? "bars" : "grouped"]: night ? ["bars", "muted"] : ["muted"],
    };
    for (const [shade, variables] of Object.entries(wanted)) {
      const colour = native?.match(new RegExp(`\\b${shade} = Color\\(0xFF(\\w{6})\\)`))?.[1];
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
});
