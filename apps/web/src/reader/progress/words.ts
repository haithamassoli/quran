import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import { dateNear } from "../plan-days";
import type { KhatmaView } from "../wird/model";
import type { Wird } from "../wird/store";
import { useWirdWords } from "../wird/words";

/** Not one that is over, nor one that begins on a day to come. */
export const khatmaUnderWay = ({ khatma, today }: Wird) =>
  khatma && khatma.finished === null && khatma.from <= today ? khatma : undefined;

/** What «تقدّمي» says in its card and on its screen, over the words of the two plans it puts together. */
export function useProgressWords() {
  const wird = useWirdWords();
  const hifz = useTranslations("Hifz");
  const t = useTranslations("Progress");
  return {
    t,
    wird,
    hifz,
    /** «الختمة ٣٤٪». Its first pages are less than one in a hundred, and a zero in this font reads as a dot. */
    khatma: ({ percent }: KhatmaView) =>
      percent
        ? t("khatma", { percent: wird.t("percent", { value: formatNumber(percent) }) })
        : t("khatmaFresh"),
    /** «٣ نوفمبر». */
    day: (day: number, today: number) => dateNear(day, today),
    /** «الثلاثاء ٣ نوفمبر». */
    weekday: (day: number, today: number) => dateNear(day, today, { weekday: "long" }),
  };
}
export type ProgressWords = ReturnType<typeof useProgressWords>;
