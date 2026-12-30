import { useTranslations } from "next-intl";
import { counted, formatNumber } from "@/lib/format";
import { listSurahs } from "@/lib/quran";
import { dateNear, dayDate, weekdayName, weekOrder } from "../plan-days";
import type { Agenda, Goal, Item, Stand, Which, WirdRecord } from "./model";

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
  /** «ص ٣٦٢–٣٨١». */
  const pagesAt = (first: number, last: number) =>
    t("pageRange", {
      range: first === last ? formatNumber(first) : `${formatNumber(first)}–${formatNumber(last)}`,
    });
  /** The pages of an item, unless some between them were read before: a range would ask for those again. */
  const where = ({ stand: { state, target, value }, first, last }: Item) => {
    const count = state === "done" ? value : target - value;
    return first !== null && last !== null && last - first < count
      ? pagesAt(first, last)
      : undefined;
  };
  /** «كل يوم», «الجمعة», «السبت، الاثنين»: 0 for Sunday. */
  const days = (weekdays: number[]) =>
    weekdays.length === 7
      ? t("everyDay")
      : weekOrder
          .filter((day) => weekdays.includes(day))
          .map(weekdayName)
          .join("، ");
  const surah = (number: number) =>
    t("surahName", { name: surahs[number - 1]?.nameArabic ?? formatNumber(number) });
  return {
    t,
    n: counted,
    /** «الختمة», «سورة الكهف». */
    name: ({ kind, surah: number }: Which) => (number ? surah(number) : t(`kind.${kind}`)),
    days,
    /** «كل جمعة», «كل يوم إلا الجمعة», «السبت، الاثنين»: the days said in a sentence of their own. */
    often: (weekdays: number[]) => {
      const [only = 0] = weekdays;
      if (weekdays.length === 1) return t(`each.${String(only) as "0"}`);
      if (weekdays.length < 6 || weekdays.length === 7) return days(weekdays);
      const rest = weekOrder.find((day) => !weekdays.includes(day)) ?? 0;
      return t("everyDayBut", { day: weekdayName(rest) });
    },
    pagesAt,
    where,
    /** «٢٠ صفحة · ص ٣٦٢–٣٨١»: what a wird asks and where. Once it is begun, what is left: its pages are those to read. */
    portion: (item: Item) => {
      const { target, value, pages, state } = item.stand;
      if (!target) return t("noAmount");
      const place = where(item);
      return place && value > 0 && state !== "done"
        ? `${t("portionLeft", { pages: amount(target - value, pages) })} · ${place}`
        : [amount(target, pages), place].filter(Boolean).join(" · ");
    },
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
    /** «٢٧». */
    dayNumber: (day: number) => dayDate(day, { day: "numeric" }),
    /** «غدًا», «أمس», «اليوم», or the day of the week. */
    dayName: (day: number, today: number) =>
      day === today
        ? t("tab.today")
        : day === today + 1
          ? t("tomorrow")
          : day === today - 1
            ? t("yesterday")
            : weekdayName(weekdayOf(day)),
    /** «١ يناير، ٤ أوراد». */
    dayLine: ({ day, items }: Agenda, today: number) =>
      `${dateNear(day, today)}، ${items.length ? t("wirdsCount", counted(items.length)) : t("state.none")}`,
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
