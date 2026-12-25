import { Check } from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import { useId } from "react";
import type { Preferences } from "../settings";
import { type Ornaments, ornamentNames, ornamentStyles, surahFrame } from ".";

/**
 * Brings the chosen theme to the middle of a [row] that opens. The sheet's dialog opens in an effect: a frame later
 * there is a layout to measure. The row alone scrolls, where `scrollIntoView` would move the sheet too.
 */
function revealChosen(row: HTMLElement | null) {
  if (!row) return;
  const frame = requestAnimationFrame(() => {
    const chosen = row.querySelector("label:has(:checked)")?.getBoundingClientRect();
    const box = row.getBoundingClientRect();
    if (chosen) row.scrollLeft += chosen.x + chosen.width / 2 - (box.x + box.width / 2);
  });
  return () => cancelAnimationFrame(frame);
}

/**
 * The themes of «السمة», each shown by the end of its surah frame as the page draws it, under the title of the
 * row that holds them in Settings and in the display sheet. Radios, so the arrows move between them. A [row] keeps
 * them on one line that scrolls sideways; the browser scrolls it to the one the arrows reach.
 */
export function OrnamentsChoice({
  preferences,
  row = false,
}: {
  preferences: Preferences;
  row?: boolean;
}) {
  const name = useId();
  return (
    <span
      className="ornaments-choice"
      data-row={row ? "" : undefined}
      ref={row ? revealChosen : undefined}
    >
      {ornamentStyles.map((style) => (
        <Choice
          key={style}
          group={name}
          style={style}
          checked={preferences.ornaments === style}
          onChoose={() => preferences.setOrnaments(style)}
        />
      ))}
    </span>
  );
}

function Choice({
  group,
  style,
  checked,
  onChoose,
}: {
  group: string;
  style: Ornaments;
  checked: boolean;
  onChoose: () => void;
}) {
  const t = useTranslations("Reader");
  const night = useTheme().resolvedTheme === "dark";
  return (
    <label>
      <input
        type="radio"
        className="sr-only"
        name={group}
        checked={checked}
        onChange={onChoose}
        aria-label={t(ornamentNames[style])}
      />
      <span
        className="ornaments-frame"
        style={{ backgroundImage: `url("${surahFrame(style, night)}")` }}
      />
      {checked && <Check aria-hidden="true" className="ornaments-tick" />}
    </label>
  );
}
