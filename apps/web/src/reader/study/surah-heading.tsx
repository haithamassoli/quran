import type { ComponentProps } from "react";
import { useFirstTranslations } from "@/i18n/use-first";

/**
 * «سورة …» above the first ayah of a surah, in the text mushaf and in the tafsir mode: it opens the surah's card. The
 * [press]es are its own in the tafsir mode; those of the text mushaf are heard above it (text-mushaf.tsx), which finds
 * the surah in `data-surah`.
 */
export function SurahHeading({
  surah,
  name,
  ...press
}: { surah: number; name: string } & Omit<ComponentProps<"button">, "name">) {
  const t = useFirstTranslations("TextMushaf");
  return (
    <h2 className="surah-title" data-zoom-anchor="">
      <button type="button" data-surah={surah} aria-haspopup="dialog" {...press}>
        {t("surah", { name })}
      </button>
    </h2>
  );
}
