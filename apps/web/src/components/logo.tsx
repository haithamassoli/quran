import { dots, letters } from "@/reader/share/logo";

/**
 * The name of the app as its icon writes it, in the ink of the theme. The madda and the dots keep the gold of the icon
 * in every «السمة», unlike the ornaments (`--gilt`), which take its colour. Decorative: what holds it gives the name.
 */
export function Logo() {
  // The box is the drawing's own bounds, so that it starts where the text below it does. Forced colours leave a fill
  // alone and replace the colour of the text, so the letters follow that one always, and the gold gives way to it there.
  return (
    <svg
      viewBox="24 16 52 68"
      className="h-10 w-auto shrink-0"
      aria-hidden="true"
      focusable="false"
    >
      <path d={letters} className="fill-current" />
      <path d={dots} className="fill-logo-gold forced-colors:fill-current" />
    </svg>
  );
}
