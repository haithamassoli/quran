import { useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import type { ReminderBook } from "@/lib/quran/reminders";
import { Sheet } from "../sheet";
import { Amount } from "./amount";
import type { Prayer, Settings } from "./model";
import type { Save } from "./section";

/** «+٢», «−١»: isolated, or the sign would land after the number in a line from right to left. */
export const signed = (minutes: number) =>
  `\u2066${minutes > 0 ? "+" : minutes < 0 ? "−" : ""}${formatNumber(Math.abs(minutes))}\u2069`;

/**
 * The minutes of each prayer: the reader's correction to its time, or the wait from its adhan to its [iqama]. Each row
 * shows the time that comes of it, to hold against the calendar of the mosque. Kept once the sheet closes, as one plan.
 */
export function MinutesSheet({
  book,
  settings,
  iqama,
  save,
  onClose,
}: {
  book: ReminderBook;
  settings: Settings;
  iqama: boolean;
  save: Save;
  onClose: () => void;
}) {
  const t = useTranslations("Reminders");
  const key = iqama ? "iqama" : "adjustments";
  const [values, setValues] = useState(settings[key]);
  const usual: number[] = JSON.parse(book.read(""))[key];
  const draft = { ...settings, [key]: values };
  const prayers: Prayer[] = JSON.parse(book.day(JSON.stringify(draft), Date.now())).prayers;
  return (
    <Sheet
      title={t(iqama ? "iqamaTimes" : "adjust")}
      onClose={() => {
        save({ [key]: values });
        onClose();
      }}
      actions={
        <button
          type="button"
          className="pill"
          disabled={values.every((value, i) => value === usual[i])}
          onClick={() => setValues(usual)}
        >
          {t("reset")}
        </button>
      }
    >
      <div className="settings settings-list">
        <p className="reminders-note">{t(iqama ? "iqamaTimesHint" : "adjustHint")}</p>
        <div className="settings-group">
          {prayers.map(({ name, time, iqamaTime }, i) => {
            const value = values[i] ?? 0;
            return (
              <Amount
                key={name}
                title={name}
                detail={
                  // The reader's own times are in the colour of the theme.
                  <small className={`block ${iqama || value ? "text-primary" : ""}`}>
                    {iqama ? iqamaTime : time}
                  </small>
                }
                label={iqama ? t("minutes", { minutes: formatNumber(value) }) : signed(value)}
                less={t("less", { what: name })}
                more={t("more", { what: name })}
                value={value}
                min={iqama ? 0 : -30}
                max={iqama ? 60 : 30}
                onChange={(next) => setValues((all) => all.map((old, n) => (n === i ? next : old)))}
              />
            );
          })}
        </div>
      </div>
    </Sheet>
  );
}
