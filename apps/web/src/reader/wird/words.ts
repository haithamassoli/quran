import { useTranslations } from "next-intl";
import { counted, formatNumber } from "@/lib/format";
import { listSurahs } from "@/lib/quran";
import { dateNear, dayDate, weekdayName, weekOrder } from "../plan-days";
import type { Goal, Stand, Which, WirdRecord } from "./model";

const surahs = listSurahs();

/** What the screens of «وردي» say, so that an amount, a time or a day has one form everywhere. */
export function useWirdWords() {
  const t = useTranslations("Wird");
  /** «١ س و١٤ د», «٤٠ د», «٣ س». */
  const time = (minutes: number) => {
    const hours = Math.floor(minutes / 60);
    const rest = minutes % 60;
    if (!hours) return t("shortMinutes", { value: formatNumber(rest) });
    if (!rest) return t("shortHours", { value: formatNumber(hours) });
    return t("shortTime", { hours: formatNumber(hours), minutes: formatNumber(rest) });
  };
  /** «١٥ دقيقة», «٢٠ صفحة». */
  const amount = (value: number, pages: boolean) =>
    t(pages ? "pagesCount" : "minutesCount", counted(value));
  /** «من دقيقتين», «قرأت صفحتين»: the amount after a word that governs it. */
  const amountAfter = (value: number, pages: boolean) =>
    value === 2 ? t(pages ? "twoPages" : "twoMinutes") : amount(value, pages);
  /** «١٠ من ٢٠ صفحة». */
  const progress = ({ value, target, pages }: Pick<Stand, "value" | "target" | "pages">) =>
    t("progressOf", { value: formatNumber(value), target: amountAfter(target, pages) });
  const surah = (number: number) =>
    t("surahName", { name: surahs[number - 1]?.nameArabic ?? formatNumber(number) });
  return {
    t,
    n: counted,
    /** «الختمة», «سورة الكهف». */
    name: ({ kind, surah: number }: Which) => (number ? surah(number) : t(`kind.${kind}`)),
    /** «كل يوم», «الجمعة», «السبت، الاثنين»: 0 for Sunday. */
    days: (weekdays: number[]) =>
      weekdays.length === 7
        ? t("everyDay")
        : weekOrder
            .filter((day) => weekdays.includes(day))
            .map(weekdayName)
            .join("، "),
    amount,
    amountAfter,
    progress,
    /** «لم تبدأ بعد · ٢٠ صفحة»: in place of a zero, which in this font is a small dot that nobody reads as a number. */
    notBegun: (asked: string | false) => [t("notBegun"), asked].filter(Boolean).join(" · "),
    /** The noun alone, under a number drawn apart from it. */
    unit: (value: number, pages: boolean) =>
      t(pages ? "pagesUnit" : "minutesUnit", { count: value }),
    /** «١٠ د», «١٢ ص»: where the full words do not fit. */
    short: (value: number, pages: boolean) =>
      pages ? t("shortPages", { value: formatNumber(value) }) : time(value),
    time,
    /** «ثلاثة أسابيع», or the days of a quicker one. */
    every: (days: number) =>
      days < 14 ? t("daysCount", counted(days)) : t("weeksCount", counted(Math.round(days / 7))),
    /** «الأحد ٢٧ ديسمبر», with its year when that is not the one of [today]. */
    day: (day: number, today: number) => dateNear(day, today, { weekday: "long" }),
    /** «٢٧ ديسمبر». */
    dayMonth: (day: number) => dayDate(day, { day: "numeric", month: "long" }),
    /** «٢٧ ديسمبر», with its year when that is not this one. */
    date: dateNear,
    /** «ديسمبر». */
    month: (day: number) => dayDate(day, { month: "long" }),
    year: (day: number) => dayDate(day, { year: "numeric" }),
    /** «الأحد», 0 for Sunday. */
    weekday: weekdayName,
    /** «ح», 0 for Sunday. */
    initial: (weekday: number) => t(`weekday.${String(weekday) as "0"}`),
  };
}
export type WirdWords = ReturnType<typeof useWirdWords>;

/** Every version of what a wird asks. */
export const goalsOf = (record: WirdRecord, { kind, surah }: Which): Goal[] =>
  kind === "surah"
    ? (record.surahs[String(surah)] ?? [])
    : record[kind === "khatma" ? "khatmaDays" : kind];

/** The goal in force: the last version, as each change takes the place of the ones of the same day and later. */
export function goalOf(record: WirdRecord, which: Which): Goal | undefined {
  const last = goalsOf(record, which).at(-1);
  return last?.ended ? undefined : last;
}

/** The days of the week [goal] asks for something on, 0 for Sunday. */
export const daysOf = (goal: Goal | undefined) =>
  (goal?.amounts ?? []).flatMap((value, day) => (value > 0 ? [day] : []));

/** What a wird asks, under its name in the list of wirds: «١٥ دقيقة في اليوم», or its week when the days differ. */
export function goalSummary(record: WirdRecord, which: Which, words: WirdWords) {
  const { t, amount } = words;
  const goal = goalOf(record, which);
  if (which.surah) return words.days(daysOf(goal));
  if (!goal || goal.unit === "open") return t("unit.open");
  const pages = goal.unit === "pages";
  const [first = 0] = goal.amounts;
  if (goal.amounts.every((value) => value === first))
    return t("aDay", { amount: amount(first, pages) });
  const sum = goal.amounts.reduce((all, value) => all + value, 0);
  return t("weekSum", { amount: pages ? amount(sum, true) : words.time(sum) });
}

/** 0 for Sunday, as the record counts the days of the week. */
export const weekdayOf = (day: number) => new Date(day * 86400000).getUTCDay();
