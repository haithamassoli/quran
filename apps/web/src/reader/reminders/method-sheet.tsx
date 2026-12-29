import { Check } from "lucide-react";
import { type Messages, useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { type ReminderBook, reminderMethods } from "@/lib/quran/reminders";
import { Sheet } from "../sheet";
import { Amount } from "./amount";
import type { Prayer, Settings } from "./model";
import { type Save, Timetable } from "./section";

type Method = keyof Messages["Reminders"]["methods"];
const methods = reminderMethods() as Method[];

/** What a method is called, and where its times are used. */
export function useMethodWords(book: ReminderBook, settings: Settings) {
  const t = useTranslations("Reminders");
  const name = (key: string) => t(`methods.${key as Method}`);
  /** What «تلقائي» comes to in the reader's place. */
  const auto = () => name(book.method(JSON.stringify({ ...settings, method: "auto" })));
  const region = (key: Method) => {
    if (key === "auto") return t("methodAutoRegion", { name: auto() });
    if (key === "custom")
      return t("methodCustomRegion", {
        fajr: formatNumber(settings.customFajr),
        isha: formatNumber(settings.customIsha),
      });
    return t(`regions.${key}`);
  };
  const { method } = settings;
  const summary =
    method === "auto"
      ? t("methodAuto", { name: auto() })
      : method === "custom"
        ? `${name(method)}: ${region("custom")}`
        : name(method);
  return { name, region, summary };
}

/**
 * Every method with the region that publishes it, under today's times as the chosen one places them; «مخصص» has its two
 * angles. What is chosen is kept once the sheet closes, so that a look through them makes one plan.
 */
export function MethodSheet({
  book,
  settings,
  save,
  onClose,
}: {
  book: ReminderBook;
  settings: Settings;
  save: Save;
  onClose: () => void;
}) {
  const t = useTranslations("Reminders");
  const [chosen, choose] = useState(() => {
    const { method, customFajr, customIsha } = settings;
    return { method, customFajr, customIsha };
  });
  const draft = { ...settings, ...chosen };
  const words = useMethodWords(book, draft);
  const prayers: Prayer[] = JSON.parse(book.day(JSON.stringify(draft), Date.now())).prayers;
  const angle = (key: "customFajr" | "customIsha", title: string) => (
    <Amount
      title={title}
      label={t("degrees", { angle: formatNumber(draft[key]) })}
      less={t("lessAngle", { what: title })}
      more={t("moreAngle", { what: title })}
      value={draft[key]}
      step={0.5}
      min={10}
      max={20}
      onChange={(value) => choose((now) => ({ ...now, [key]: value }))}
    />
  );
  return (
    <Sheet
      title={t("method")}
      onClose={() => {
        save(chosen);
        onClose();
      }}
    >
      <div className="settings settings-list">
        <Timetable prayers={prayers} />
        <div className="settings-group">
          {methods.map((key) => (
            <button
              key={key}
              type="button"
              className="settings-row"
              aria-pressed={draft.method === key}
              onClick={() => choose((now) => ({ ...now, method: key }))}
            >
              <span className="flex-1">
                {words.name(key)}
                <small className="block text-muted-foreground">{words.region(key)}</small>
              </span>
              {draft.method === key && (
                <Check aria-hidden="true" className="size-5 shrink-0 text-primary" />
              )}
            </button>
          ))}
          {draft.method === "custom" && (
            <>
              {angle("customFajr", t("fajrAngle"))}
              {angle("customIsha", t("ishaAngle"))}
            </>
          )}
        </div>
      </div>
    </Sheet>
  );
}
