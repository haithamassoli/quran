import type { createTranslator, Messages } from "next-intl";
import { counted } from "@/lib/format";
import { listSurahs } from "@/lib/quran";
import type { Stand } from "../wird/model";
import type { Ask, Known } from "./model";

type T = ReturnType<typeof createTranslator<Messages>>;

/** Fajr to Isha. */
export const prayers = ["0", "1", "2", "3", "4"] as const;
const texts = ["0", "1", "2", "3", "4", "5", "6"] as const;

/** `ReminderText` of shared/core: the words the planner writes, with the marks its templates have. */
export function reminderText(t: T): string {
  const say = (key: "prayer" | "now" | "before" | "iqama") =>
    t(`Reminders.text.${key}`, { prayer: "%1$s" });
  const about = (key: "morning" | "evening" | "afterPrayer" | "night" | "friday") => ({
    title: t(`Reminders.${key}`),
    body: t(`Reminders.text.${key}`),
  });
  return JSON.stringify({
    prayers: prayers.map((n) => t(`Reminders.text.prayers.${n}`)),
    adhkar: texts.map((n) => t(`Reminders.text.adhkar.${n}`)),
    duas: texts.map((n) => t(`Reminders.text.duas.${n}`)),
    am: t("Reminders.text.am"),
    pm: t("Reminders.text.pm"),
    jumuah: t("Reminders.text.jumuah"),
    myLocation: t("Reminders.text.myLocation"),
    prayer: say("prayer"),
    now: say("now"),
    before: say("before"),
    iqama: say("iqama"),
    morning: about("morning"),
    evening: about("evening"),
    afterPrayer: about("afterPrayer"),
    night: about("night"),
    friday: about("friday"),
    dhikrTitle: t("Reminders.text.dhikrTitle"),
    portion: { title: t("Reminders.text.portion"), body: t("Reminders.text.portionBody") },
    wirdTitle: t("Reminders.text.wirdTitle"),
    wirdAnd: t("Reminders.text.wirdAnd", { one: "%1$s", other: "%2$s" }),
  });
}

/** «١٥ دقيقة من القراءة، و٤ صفحات من ختمتك»: the whole portion and not what is left, so that it stands all day. */
export function wirdAlerts(asks: Ask[], t: T): Known["wirdDays"] {
  const part = ({ kind, surah, target, pages }: Stand) => {
    const amount = t(pages ? "Wird.pagesCount" : "Wird.minutesCount", counted(target));
    if (kind === "khatma") return t("Reminders.text.wirdKhatma", { amount });
    if (kind === "reading") return t("Reminders.text.wirdReading", { amount });
    if (kind === "tafsir") return t("Reminders.text.wirdTafsir", { amount });
    return t("Wird.surahName", { name: listSurahs()[(surah ?? 1) - 1]?.nameArabic ?? "" });
  };
  return asks.map(({ day, part: of, open, stands }) => ({
    day,
    part: of,
    body: open
      ? t("Reminders.text.wirdOpen")
      : stands.map(part).reduce((one, other) => t("Reminders.text.wirdAnd", { one, other })),
  }));
}
