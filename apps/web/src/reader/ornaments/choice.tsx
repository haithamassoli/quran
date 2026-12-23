import { Check } from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
import { useId } from "react";
import type { Preferences } from "../settings";
import { type Ornaments, ornamentStyles, useSurahFrame } from ".";

const names = {
  classic: "ornamentsClassic",
  green: "ornamentsGreen",
  blue: "ornamentsBlue",
} as const;

/**
 * The themes of «السمة», each shown by the end of its surah frame as the page draws it, under the title of the
 * row that holds them in Settings and in the display sheet. Radios, so the arrows move between them.
 */
export function OrnamentsChoice({ preferences }: { preferences: Preferences }) {
  const name = useId();
  return (
    <span className="ornaments-choice">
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
  const frame = useSurahFrame(style, night);
  return (
    <label>
      <input
        type="radio"
        className="sr-only"
        name={group}
        checked={checked}
        onChange={onChoose}
        aria-label={t(names[style])}
      />
      {frame === null ? (
        <span aria-hidden="true">{t(names[style])}</span>
      ) : (
        <span
          className="ornaments-frame"
          style={frame ? { backgroundImage: `url("${frame}")` } : undefined}
        />
      )}
      {checked && <Check aria-hidden="true" className="ornaments-tick" />}
    </label>
  );
}
