/*
 * «آي» as the app icon draws it, outlined from Thmanyah Serif Display: that face is not among the site's fonts. The
 * outlines are the ones of docs/store/icon.svg, which all the icons are drawn from; a change of the icon belongs here
 * too.
 */
const LETTERS =
  "M58.25 42.04C58.83 40.3 59.51 37.93 59.51 35.87C59.51 32.5 57.46 31.02 54.45 31.02C47.76 31.02 39.48 38.24 39.48 46.94C39.48 51.05 41.33 53.58 45.7 54.53L56.51 56.85C51.71 58.86 42.96 60.65 37.01 60.65C31.26 60.65 26.36 58.49 26.36 51.53C26.36 49.26 27.1 45.99 27.89 43.04H26.83C24.93 48.26 24.09 53.48 24.09 57.12C24.09 66.76 30.05 70.61 37.27 70.61C43.33 70.61 51.24 67.87 55.67 64.5L57.67 55.59C58.25 53 57.35 48.95 51.19 47.52L40.33 45.04L40.59 44.73C41.75 43.41 47.29 39.62 51.98 39.62C53.82 39.62 55.88 40.2 57.51 42.04ZM70.85 25.38H69.79L65 31.29L66.79 63.13H67.84L70.64 54.48C71.27 52.48 71.59 50.42 71.59 48.31V38.4L73.69 35.93Z";
const MADDA_AND_DOTS =
  "M45.55 79.57C45.6 79.52 45.6 78.83 45.55 78.78L41.12 74.35L37.16 78.31L33.21 74.35L28.73 78.83V79.52L33.21 84L37.16 80.05L41.12 84ZM60.99 21.53 61.57 22.11 64.21 20.85C65.79 20.85 68.69 23.12 70.8 23.12C73.27 23.12 74.43 21.06 75.91 16.47L75.17 16C74.12 17.9 73.17 19.06 71.8 19.06C69.85 19.06 67.63 16.69 65.63 16.69C64.84 16.69 64.1 17.05 63.42 18.06Z";

/**
 * The name of the app as its icon writes it, in the ink of the theme. The madda and the dots keep the gold of the icon
 * in every «السمة», unlike the ornaments (`--gilt`), which take its colour. Decorative: what holds it gives the name.
 */
export function Logo({ className = "" }: { className?: string }) {
  // The box is the drawing's own bounds, so that it starts where the text below it does.
  return (
    <svg
      viewBox="24 16 52 68"
      className={`w-auto shrink-0 ${className}`}
      aria-hidden="true"
      focusable="false"
    >
      <path d={LETTERS} className="fill-foreground" />
      <path d={MADDA_AND_DOTS} className="fill-logo-gold" />
    </svg>
  );
}
