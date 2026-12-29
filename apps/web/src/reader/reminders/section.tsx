/**
 * «الإشعارات», the section of Settings, a split point of its own (features.ts): it brings the calculation of the times
 * and the records of «وردي» and «حفظي». The phones part it over several pages (native `settings/RemindersScreen.kt`);
 * here it is one, without what a browser does not have: sounds of its own, and a say in a silent phone.
 */
import { useTranslations } from "next-intl";
import { useCallback, useEffect, useMemo, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import type { ReminderBook } from "@/lib/quran/reminders";
import { useHifz } from "../hifz/store";
import { LinkRow } from "../link-row";
import { useKept } from "../record";
import type { SettingId } from "../settings-catalog";
import { SwitchRow } from "../switch-row";
import { wirdsOf } from "../wird/parts";
import { useWird } from "../wird/store";
import { useWirdWords } from "../wird/words";
import { Access, Preview } from "./access";
import { LocationSheet, usePlaceLabel } from "./location-sheet";
import { MethodSheet, useMethodWords } from "./method-sheet";
import { MinutesSheet, signed } from "./minutes-sheet";
import { isOn, type Prayer, type Settings, type Time } from "./model";
import { askAccess, useAccess } from "./permission";
import { keepReminders } from "./plan";
import {
  loadBook,
  readReminders,
  saveReminders,
  storedReminders,
  subscribeReminders,
} from "./store";
import { prayers as prayerIds } from "./words";

export type Leave = (way: "WIRD" | "HIFZ_PLAN") => void;
export type Save = (changes: Partial<Settings>) => void;

export function ReminderRows({ onLeave }: { onLeave: Leave }) {
  const t = useTranslations("Reader");
  const [book, setBook] = useState<ReminderBook>();
  const [failed, setFailed] = useState(false);
  const load = useCallback(() => {
    setFailed(false);
    loadBook().then(setBook, () => setFailed(true));
  }, []);
  useEffect(load, [load]);
  // The plan follows from here on, also for a reader who had no reminder when the site opened.
  useEffect(keepReminders, []);
  if (book) return <Rows book={book} onLeave={onLeave} />;
  return failed ? (
    <div className="settings-group">
      <LinkRow title={t("error")} summary={t("retry")} onClick={load} />
    </div>
  ) : (
    <p role="status" className="m-auto p-6">
      {t("coming")}
    </p>
  );
}

function Rows({ book, onLeave }: { book: ReminderBook; onLeave: Leave }) {
  const t = useTranslations("Reminders");
  const text = useSyncExternalStore(subscribeReminders, storedReminders, () => "");
  const settings = useMemo(() => readReminders(book, text), [book, text]);
  const access = useAccess();
  const keep = useKept((changes: Partial<Settings>) => saveReminders(book, changes));
  const save: Save = (changes) => {
    keep(changes);
    // Within the press itself, which Safari and Firefox ask for.
    if (isOn({ ...settings, ...changes }) && access === "default") void askAccess();
  };
  const today = useMemo(
    () => JSON.parse(book.day(JSON.stringify(settings), Date.now())).prayers as Prayer[],
    [book, settings],
  );
  // Nothing here would ever come: the page says what to do instead.
  if (access === "install" || access === "unsupported") return <Access access={access} on />;
  return (
    <>
      <Access access={access} on={isOn(settings)} />
      <h3>{t("prayer")}</h3>
      <PrayerRows settings={settings} save={save} />
      <h3>{t("dhikr")}</h3>
      <DhikrRows settings={settings} save={save} />
      <h3>{t("plans")}</h3>
      <PlanRows book={book} settings={settings} save={save} onLeave={onLeave} />
      <h3>{t("times")}</h3>
      <TimesRows book={book} settings={settings} save={save} today={today} />
      <Preview access={access} />
    </>
  );
}

interface Rows {
  settings: Settings;
  save: Save;
}

/** The names of the prayers, Fajr to Isha. */
function usePrayerNames() {
  const t = useTranslations("Reminders.text.prayers");
  return prayerIds.map((n) => t(n));
}

function PrayerRows({ settings, save }: Rows) {
  const t = useTranslations("Reminders");
  const names = usePrayerNames();
  const chosen = settings.prayers;
  return (
    <div className="settings-group">
      <SwitchRow
        setting="PRAYER_ALERTS"
        title={t("all")}
        summary={t("allHint")}
        checked={chosen.length === names.length}
        onChange={() =>
          save({ prayers: chosen.length === names.length ? [] : names.map((_, i) => i) })
        }
      />
      {/* biome-ignore lint/a11y/useSemanticElements: a fieldset would need its legend, which the row above shows. */}
      <div role="group" aria-label={t("allHint")} className="settings-row reminders-prayers">
        {names.map((name, i) => {
          const on = chosen.includes(i);
          return (
            <button
              key={name}
              type="button"
              className="check-chip"
              aria-pressed={on}
              onClick={() =>
                save({ prayers: on ? chosen.filter((n) => n !== i) : [...chosen, i].sort() })
              }
            >
              {name}
            </button>
          );
        })}
      </div>
      <ChoiceRow
        setting="BEFORE_ADHAN"
        disabled={!chosen.length}
        title={t("before")}
        summary={t("beforeHint")}
        value={settings.beforeMinutes}
        choices={Array.from({ length: 31 }, (_, i) => i)}
        name={(minutes) => (minutes ? t("minutes", { minutes: formatNumber(minutes) }) : t("off"))}
        onChange={(beforeMinutes) => save({ beforeMinutes })}
      />
      <SwitchRow
        setting="IQAMA_ALERT"
        disabled={!chosen.length}
        title={t("iqamaAlert")}
        summary={t("iqamaAlertHint")}
        checked={settings.iqamaAlert}
        onChange={() => save({ iqamaAlert: !settings.iqamaAlert })}
      />
    </div>
  );
}

const counts = [0, 1, 2, 3, 4, 5, 6, 7, 8, 12, 16, 24, 32];
const kinds = ["tasbih", "istighfar", "salawat"] as const;

function DhikrRows({ settings, save }: Rows) {
  const t = useTranslations("Reminders");
  const row = (
    key: "morning" | "evening" | "afterPrayer" | "night" | "friday",
    setting: SettingId,
  ) => (
    <SwitchRow
      setting={setting}
      title={t(key)}
      summary={t(`${key}Hint`)}
      checked={settings[key]}
      onChange={() => save({ [key]: !settings[key] })}
    />
  );
  const chosen = settings.dailyKinds;
  return (
    <div className="settings-group">
      {row("morning", "MORNING")}
      {row("evening", "EVENING")}
      {row("afterPrayer", "AFTER_PRAYER")}
      <ChoiceRow
        setting="THROUGH_DAY"
        title={t("throughDay")}
        summary={t("throughDayHint")}
        value={settings.dailyCount}
        choices={counts}
        name={(count) => (count ? formatNumber(count) : t("off"))}
        onChange={(dailyCount) => save({ dailyCount })}
      />
      {settings.dailyCount > 0 && (
        <fieldset className="settings-row column">
          <legend className="sr-only">{t("kinds")}</legend>
          <span aria-hidden="true">{t("kinds")}</span>
          <div className="flex flex-wrap gap-2">
            {kinds.map((kind) => {
              const on = chosen.includes(kind);
              return (
                <button
                  key={kind}
                  type="button"
                  className="check-chip"
                  aria-pressed={on}
                  // One of them has to stay.
                  disabled={on && chosen.length === 1}
                  onClick={() =>
                    save({ dailyKinds: on ? chosen.filter((k) => k !== kind) : [...chosen, kind] })
                  }
                >
                  {t(`kind.${kind}`)}
                </button>
              );
            })}
          </div>
        </fieldset>
      )}
      {row("night", "NIGHT")}
      {row("friday", "FRIDAY")}
    </div>
  );
}

/** After each prayer first, as most portions follow one, then the clock, as on the phones. */
const times: Time[] = [
  ...[0, 1, 2, 3, 4].map((prayer) => ({ prayer, minute: 0 })),
  ...Array.from({ length: 39 }, (_, i) => ({ prayer: null, minute: 4 * 60 + i * 30 })),
];
const idOf = (time: Time | null) =>
  time === null ? "together" : time.prayer === null ? `m${time.minute}` : `p${time.prayer}`;

const clock = new Intl.DateTimeFormat("ar-u-nu-arab", {
  hour: "numeric",
  minute: "2-digit",
  hour12: true,
  timeZone: "UTC",
});

/** When [title] comes: one list for both ways of saying it. [together] offers the time of the other wirds too. */
function TimeRow({
  title,
  at,
  together,
  onChange,
}: {
  title: string;
  at: Time | null;
  together?: boolean;
  onChange: (at: Time | null) => void;
}) {
  const t = useTranslations("Reminders");
  const names = usePrayerNames();
  const listed = [...(together ? [null] : []), ...times];
  // A time that a phone's settings hold and the list does not is still the one in force.
  if (at && !listed.some((time) => idOf(time) === idOf(at))) listed.push(at);
  return (
    <ChoiceRow
      title={title}
      value={idOf(at)}
      choices={listed.map(idOf)}
      name={(id) => {
        const time = listed.find((time) => idOf(time) === id);
        if (!time) return t("together");
        return time.prayer === null
          ? clock.format(time.minute * 60_000)
          : t("after", { prayer: names[time.prayer] ?? "" });
      }}
      onChange={(id) => onChange(listed.find((time) => idOf(time) === id) ?? null)}
    />
  );
}

/**
 * The reminders of «وردي» and of the portion of «حفظي». One without anything to remind of is a row that leads to where it
 * begins: its switch would promise a notification that never comes.
 */
function PlanRows({
  book,
  settings,
  save,
  onLeave,
}: Rows & { book: ReminderBook; onLeave: Leave }) {
  const t = useTranslations("Reminders");
  const plans = useTranslations("Settings");
  const words = useWirdWords();
  const { record } = useWird();
  const { view } = useHifz();
  const wirds = wirdsOf(record);
  const surahs = wirds.flatMap(({ surah }) => surah ?? []);
  const stored = JSON.stringify(settings);
  const timeOf = (surah: number): Time | null =>
    JSON.parse(book.surahTime(stored, surah) ?? "null");
  const wirdTime: Time = { prayer: settings.wirdPrayer, minute: settings.wirdMinute };
  // A surah that is the only wird needs one time and not two, whichever it has.
  const alone = wirds.length === 1;
  const together = surahs.length < wirds.length || surahs.some((n) => timeOf(n) === null);
  const own = surahs.filter((surah) => !(alone && timeOf(surah) === null));
  return (
    <div className="settings-group">
      {wirds.length || settings.wird ? (
        <SwitchRow
          setting="WIRD_REMINDER"
          title={t("wird")}
          summary={t(own.some((n) => timeOf(n) !== null) && !alone ? "wirdHintSurahs" : "wirdHint")}
          checked={settings.wird}
          onChange={() => save({ wird: !settings.wird })}
        />
      ) : (
        <LinkRow
          setting="WIRD_REMINDER"
          title={t("wird")}
          summary={plans("wirdStart")}
          onClick={() => onLeave("WIRD")}
        />
      )}
      {settings.wird && (together || !wirds.length) && (
        <TimeRow
          title={t("when")}
          at={wirdTime}
          onChange={(at) =>
            at &&
            save({ wirdPrayer: at.prayer, ...(at.prayer === null && { wirdMinute: at.minute }) })
          }
        />
      )}
      {settings.wird &&
        own.map((surah) => (
          <TimeRow
            key={surah}
            title={words.name({ kind: "surah", surah })}
            at={timeOf(surah)}
            together={!alone}
            onChange={(at) => save({ wirdSurahs: { ...settings.wirdSurahs, [surah]: at } })}
          />
        ))}
      {view.started || settings.portion ? (
        <SwitchRow
          setting="PORTION_REMINDER"
          title={t("portion")}
          summary={t("portionHint")}
          checked={settings.portion}
          onChange={() => save({ portion: !settings.portion })}
        />
      ) : (
        <LinkRow
          setting="PORTION_REMINDER"
          title={t("portion")}
          summary={plans("hifzStart")}
          onClick={() => onLeave("HIFZ_PLAN")}
        />
      )}
      {settings.portion && (
        <TimeRow
          title={t("when")}
          at={{ prayer: settings.portionPrayer, minute: settings.portionMinute }}
          onChange={(at) =>
            at &&
            save({
              portionPrayer: at.prayer,
              ...(at.prayer === null && { portionMinute: at.minute }),
            })
          }
        />
      )}
    </div>
  );
}

function TimesRows({
  book,
  settings,
  save,
  today,
}: Rows & { book: ReminderBook; today: Prayer[] }) {
  const t = useTranslations("Reminders");
  const names = usePrayerNames();
  const place = usePlaceLabel(book, settings);
  const method = useMethodWords(book, settings);
  const [sheet, open] = useState<"location" | "method" | "adjust" | "iqama">();
  const close = () => open(undefined);
  const adjusted = settings.adjustments.flatMap((minutes, i) =>
    minutes ? `${names[i]} ${signed(minutes)}` : [],
  );
  return (
    <>
      <Timetable prayers={today} />
      <div className="settings-group">
        <LinkRow
          setting="LOCATION"
          title={t("location")}
          summary={place}
          onClick={() => open("location")}
        />
        <LinkRow
          setting="METHOD"
          title={t("method")}
          summary={method.summary}
          onClick={() => open("method")}
        />
        <SwitchRow
          setting="HANAFI"
          title={t("hanafi")}
          summary={t("hanafiHint")}
          checked={settings.hanafi}
          onChange={() => save({ hanafi: !settings.hanafi })}
        />
        <LinkRow
          setting="ADJUST"
          title={t("adjust")}
          summary={adjusted.join("، ") || t("adjustNone")}
          onClick={() => open("adjust")}
        />
        <LinkRow
          setting="IQAMA_TIMES"
          title={t("iqamaTimes")}
          summary={t("iqamaSummary", { minutes: settings.iqama.map(formatNumber).join("، ") })}
          onClick={() => open("iqama")}
        />
        <SwitchRow
          setting="JUMUAH"
          title={t("jumuah")}
          summary={t("jumuahHint")}
          checked={settings.jumuah}
          onChange={() => save({ jumuah: !settings.jumuah })}
        />
      </div>
      <p className="reminders-note">{t("estimate")}</p>
      {sheet === "location" && (
        <LocationSheet book={book} settings={settings} save={save} onClose={close} />
      )}
      {sheet === "method" && (
        <MethodSheet book={book} settings={settings} save={save} onClose={close} />
      )}
      {(sheet === "adjust" || sheet === "iqama") && (
        <MinutesSheet
          book={book}
          settings={settings}
          iqama={sheet === "iqama"}
          save={save}
          onClose={close}
        />
      )}
    </>
  );
}

/** Today's five times, over what they are worked out from. */
export function Timetable({ prayers }: { prayers: Prayer[] }) {
  return (
    <dl className="reminders-times">
      {prayers.map(({ atMillis, name, time }) => (
        <div key={atMillis}>
          <dt>{name}</dt>
          <dd>{time}</dd>
        </div>
      ))}
    </dl>
  );
}

/** A row with one of several values, chosen in the browser's own list. */
function ChoiceRow<T extends string | number>({
  setting,
  title,
  summary,
  value,
  choices,
  name,
  disabled,
  onChange,
}: {
  setting?: SettingId;
  title: string;
  summary?: string;
  value: T;
  choices: T[];
  name: (value: T) => string;
  disabled?: boolean;
  onChange: (value: T) => void;
}) {
  return (
    <label className="settings-row" data-setting={setting}>
      <span className="min-w-0 flex-1">
        {title}
        {summary && <small className="block text-muted-foreground">{summary}</small>}
      </span>
      <select
        className="pill max-w-[68%] bg-muted disabled:opacity-50"
        aria-label={title}
        value={String(value)}
        disabled={disabled}
        onChange={(event) => {
          const chosen = choices.find((choice) => String(choice) === event.target.value);
          if (chosen !== undefined) onChange(chosen);
        }}
      >
        {choices.map((choice) => (
          <option key={choice} value={String(choice)}>
            {name(choice)}
          </option>
        ))}
      </select>
    </label>
  );
}
