import { useTranslations } from "next-intl";
import { Sheet } from "../sheet";

/**
 * «مفتاح ألوان التجويد»: what each colour of the tajweed mushaf marks. Opened from the palette beside the mode while
 * the tajweed mushaf shows.
 */
export function TajweedKey({ onClose }: { onClose: () => void }) {
  const t = useTranslations("Tajweed");
  return (
    <Sheet title={t("key")} onClose={onClose}>
      <p className="p-5 leading-8">{t("keyIntro")}</p>
    </Sheet>
  );
}
