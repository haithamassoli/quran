import { useTranslations } from "next-intl";
import type { CSSProperties } from "react";
import { Sheet } from "../sheet";
import { supportsColour } from "./fonts";
import { rules } from "./layout";
import "./tajweed.css";

/**
 * «مفتاح ألوان التجويد»: what each colour of the tajweed mushaf marks, in the native order and words
 * (`TajweedKeyButton`). Opened from the palette beside the mode while the tajweed mushaf shows. Each swatch takes
 * the colour the page draws in the current theme (tajweed.css picks the dark one on a dark page), from the table
 * the fonts are painted with, so the key and the letters cannot disagree.
 */
export function TajweedKey({ onClose }: { onClose: () => void }) {
  const t = useTranslations("Tajweed");
  return (
    <Sheet title={t("key")} onClose={onClose}>
      <ul className="flex flex-col gap-3.5 px-5 pt-4 pb-2">
        {rules.map((rule) => (
          <li key={rule.name} className="flex items-center gap-3 leading-7">
            <span
              aria-hidden="true"
              className="tajweed-swatch"
              style={{ "--light": rule.light, "--dark": rule.dark } as CSSProperties}
            />
            {t(rule.name)}
          </li>
        ))}
      </ul>
      {!supportsColour() && <p className="px-5 pt-2 text-sm leading-6">{t("unsupported")}</p>}
      <p className="px-5 pt-2 pb-5 text-muted-foreground text-sm leading-6">{t("source")}</p>
    </Sheet>
  );
}
