import type { SettingsEntry } from "@/lib/quran";
import { ornamentNames, ornamentStyles } from "./ornaments";

/**
 * The sections of Settings and what each holds, for its directory and its search. The names are those of
 * `SettingsSection` and `SettingId` in shared/core, which adds the other words readers use for each of them, so a
 * query finds the same thing here and on the phones. A row carries its name in `data-setting`, where a result leads.
 *
 * The web has no widgets and no list of downloads: the offline copy of the mushaf is about reading, and is there. The
 * sections of the account and of the notifications are shown where the build names a server for them
 * (src/account/present.ts, reminders/present.ts).
 */
export const sections = {
  ACCOUNT: { title: "Account.title", summary: "Account.summary" },
  APPEARANCE: { title: "Settings.appearance", summary: "Settings.appearanceSummary" },
  READING: { title: "Settings.reading", summary: "Settings.readingSummary" },
  MEMORIZATION: { title: "Settings.memorization", summary: "Settings.memorizationSummary" },
  NOTIFICATIONS: { title: "Reminders.title", summary: "Reminders.summary" },
  BACKUP: { title: "Backup.title", summary: "Settings.backupSummary" },
  HELP: { title: "Settings.help", summary: "Settings.helpSummary" },
} as const;

/** The directory's groups, parted by a gap: the account, how the app looks and works, the reader's data, help. */
export const sectionGroups = [
  ["ACCOUNT"],
  ["APPEARANCE", "READING", "MEMORIZATION", "NOTIFICATIONS"],
  ["BACKUP"],
  ["HELP"],
] as const satisfies SectionId[][];

/** Every setting by its section, in the order of the rows; [options] are the names of the choices a row offers. */
export const settings = {
  SYNC_NOW: { section: "ACCOUNT", title: "Account.syncNow" },
  SIGN_OUT: { section: "ACCOUNT", title: "Account.signOut" },
  DELETE_ACCOUNT: { section: "ACCOUNT", title: "Account.delete", summary: "Account.deleteSummary" },
  THEME: {
    section: "APPEARANCE",
    title: "Header.theme",
    options: [
      "Header.themeOptions.system",
      "Header.themeOptions.light",
      "Header.themeOptions.dark",
    ],
  },
  ORNAMENTS: {
    section: "APPEARANCE",
    title: "Reader.ornaments",
    options: ornamentStyles.map((style) => `Reader.${ornamentNames[style]}` as const),
  },
  CREAM_BACKGROUND: {
    section: "APPEARANCE",
    title: "Reader.cream",
    summary: "ScrollNav.creamSummary",
  },
  WHITE_BACKGROUND: {
    section: "APPEARANCE",
    title: "Reader.white",
    summary: "ScrollNav.whiteSummary",
  },
  BLACK_BACKGROUND: {
    section: "APPEARANCE",
    title: "Reader.black",
    summary: "ScrollNav.blackSummary",
  },
  VERTICAL_SCROLL: {
    section: "READING",
    title: "Reader.direction",
    options: ["Reader.horizontal", "Reader.verticalChoice"],
  },
  KEEP_AWAKE: { section: "READING", title: "Reader.wake", summary: "ScrollNav.wakeSummary" },
  TOPIC_SECTIONS: {
    section: "READING",
    title: "Reader.topics",
    summary: "ScrollNav.topicsSummary",
  },
  SIMILAR_MARKS: {
    section: "READING",
    title: "Reader.similarMarks",
    summary: "ScrollNav.similarMarksSummary",
  },
  OFFLINE: { section: "READING", title: "Reader.offline", summary: "Reader.offlineInfo" },
  TEXT_SIZE: {
    section: "READING",
    title: "Reader.textSize",
    // Not options, which would put this before the tafsirs themselves for «تفسير».
    summary: "Settings.textSizeSummary",
  },
  WIRD: { section: "MEMORIZATION", title: "Wird.title" },
  HIFZ_PLAN: { section: "MEMORIZATION", title: "Settings.hifzPlan" },
  MARK_COLOR: { section: "MEMORIZATION", title: "Practice.defaultColor" },
  WORD_BY_WORD: {
    section: "MEMORIZATION",
    title: "Practice.byWord",
    summary: "Practice.byWordSummary",
  },
  HIDE_GUIDES: {
    section: "MEMORIZATION",
    title: "Practice.hideGuides",
    summary: "Practice.hideGuidesSummary",
  },
  HIDE_NUMBERS: {
    section: "MEMORIZATION",
    title: "Practice.hideNumbers",
    summary: "Practice.hideNumbersSummary",
  },
  TEACHER: {
    section: "MEMORIZATION",
    title: "Practice.teacher",
    summary: "Practice.teacherSummary",
  },
  VIBRATION: {
    section: "MEMORIZATION",
    title: "Practice.vibration",
    summary: "Practice.vibrationSummary",
  },
  CHECKING: {
    section: "MEMORIZATION",
    title: "Practice.checks",
    options: [
      "Practice.level.easy",
      "Practice.level.normal",
      "Practice.level.strict",
      "Practice.group.letters",
      "Practice.group.vowels",
      "Practice.group.madd",
      "Practice.group.tafkheem",
      "Practice.group.ghunna",
      "Practice.group.qalqalah",
    ],
  },
  PRAYER_ALERTS: {
    section: "NOTIFICATIONS",
    title: "Reminders.all",
    summary: "Reminders.allHint",
  },
  BEFORE_ADHAN: { section: "NOTIFICATIONS", title: "Reminders.before" },
  IQAMA_ALERT: {
    section: "NOTIFICATIONS",
    title: "Reminders.iqamaAlert",
    summary: "Reminders.iqamaAlertHint",
  },
  MORNING: {
    section: "NOTIFICATIONS",
    title: "Reminders.morning",
    summary: "Reminders.morningHint",
  },
  EVENING: {
    section: "NOTIFICATIONS",
    title: "Reminders.evening",
    summary: "Reminders.eveningHint",
  },
  AFTER_PRAYER: {
    section: "NOTIFICATIONS",
    title: "Reminders.afterPrayer",
    summary: "Reminders.afterPrayerHint",
  },
  THROUGH_DAY: {
    section: "NOTIFICATIONS",
    title: "Reminders.throughDay",
    summary: "Reminders.throughDayHint",
  },
  NIGHT: { section: "NOTIFICATIONS", title: "Reminders.night", summary: "Reminders.nightHint" },
  FRIDAY: { section: "NOTIFICATIONS", title: "Reminders.friday", summary: "Reminders.fridayHint" },
  WIRD_REMINDER: {
    section: "NOTIFICATIONS",
    title: "Reminders.wird",
    summary: "Reminders.wirdHint",
  },
  PORTION_REMINDER: {
    section: "NOTIFICATIONS",
    title: "Reminders.portion",
    summary: "Reminders.portionHint",
  },
  LOCATION: { section: "NOTIFICATIONS", title: "Reminders.location" },
  METHOD: { section: "NOTIFICATIONS", title: "Reminders.method" },
  HANAFI: { section: "NOTIFICATIONS", title: "Reminders.hanafi", summary: "Reminders.hanafiHint" },
  ADJUST: { section: "NOTIFICATIONS", title: "Reminders.adjust", summary: "Reminders.adjustHint" },
  IQAMA_TIMES: {
    section: "NOTIFICATIONS",
    title: "Reminders.iqamaTimes",
    summary: "Reminders.iqamaTimesHint",
  },
  JUMUAH: { section: "NOTIFICATIONS", title: "Reminders.jumuah", summary: "Reminders.jumuahHint" },
  BACKUP_EXPORT: { section: "BACKUP", title: "Backup.export", summary: "Backup.exportSummary" },
  BACKUP_IMPORT: { section: "BACKUP", title: "Backup.import", summary: "Backup.importSummary" },
  BACKUP_UNDO: { section: "BACKUP", title: "Backup.undo", summary: "Backup.undoSummary" },
  TOUR: { section: "HELP", title: "Reader.tour" },
  SHARE: { section: "HELP", title: "Reader.shareApp", summary: "ScrollNav.shareAppSummary" },
  FEEDBACK: { section: "HELP", title: "Reader.feedback", summary: "ScrollNav.feedbackSummary" },
  ABOUT: { section: "HELP", title: "Reader.about" },
} as const satisfies Record<string, Setting>;

/**
 * The screens outside Settings that readers look for in it (`SettingsPlace` in shared/core), after everything Settings
 * holds; [way] is where each is reached without the search.
 */
export const places = {
  TESTS: { title: "Settings.tests", way: "Hifz.title" },
  RECITER: { title: "Audio.reciter", way: "Reader.listening" },
  SPEED: { title: "Audio.speed", way: "Reader.listening" },
  TAFSIRS: { title: "Study.picker", way: "Study.tafsir" },
  PROGRESS: { title: "Progress.title", way: "Reader.settings" },
} as const;

interface Setting {
  section: SectionId;
  title: string;
  summary?: string;
  options?: readonly string[];
}

export type SectionId = keyof typeof sections;
export type SettingId = keyof typeof settings;
export type PlaceId = keyof typeof places;
/** What a result of the search leads to. */
export type TargetId = SectionId | SettingId | PlaceId;
type Row = (typeof settings)[SettingId];
/** The messages the catalog names. */
export type SettingsText =
  | (typeof sections)[SectionId]["title" | "summary"]
  | (typeof places)[PlaceId]["title" | "way"]
  | Row["title"]
  | Extract<Row, { summary: string }>["summary"]
  | Extract<Row, { options: readonly string[] }>["options"][number];

export const isSection = (id: TargetId): id is SectionId => id in sections;
export const isPlace = (id: TargetId): id is PlaceId => id in places;

/**
 * What the search looks through: each section, then its settings, and the places outside. [offline] and [undo] say
 * whether this browser keeps the mushaf and whether there is an import to undo, [accounts] whether this site has
 * accounts and [signedIn] whether the reader has one here, [coloured] whether the «السمة» gives the page a colour,
 * [vibrates] whether the device can vibrate, [reminders] whether this site can send them and [pushes] whether this
 * browser takes them, so that no result leads to a row that is not there.
 */
export function settingsEntries(
  text: (key: SettingsText) => string,
  {
    offline,
    undo,
    coloured,
    vibrates,
    accounts,
    signedIn,
    reminders,
    pushes,
  }: {
    offline: boolean;
    undo: boolean;
    coloured: boolean;
    vibrates: boolean;
    accounts: boolean;
    signedIn: boolean;
    reminders: boolean;
    pushes: boolean;
  },
): SettingsEntry<TargetId>[] {
  const rows = (Object.keys(settings) as SettingId[]).filter(
    (id) =>
      (id !== "OFFLINE" || offline) &&
      (id !== "BACKUP_UNDO" || undo) &&
      (id !== "CREAM_BACKGROUND" || coloured) &&
      (id !== "VIBRATION" || vibrates) &&
      (settings[id].section !== "ACCOUNT" || (accounts && signedIn)) &&
      (settings[id].section !== "NOTIFICATIONS" || (reminders && pushes)),
  );
  const shown = (Object.keys(sections) as SectionId[]).filter(
    (id) => (id !== "ACCOUNT" || accounts) && (id !== "NOTIFICATIONS" || reminders),
  );
  const own = shown.flatMap((section) => {
    const { title, summary } = sections[section];
    const whole = { id: section, title: text(title), section: "", summary: text(summary) };
    const held = rows
      .filter((id) => settings[id].section === section)
      .map((id) => {
        const row: Row = settings[id];
        return {
          id,
          title: text(row.title),
          section: whole.title,
          summary: "summary" in row ? text(row.summary) : "",
          options: "options" in row ? row.options.map((option) => text(option)) : [],
        };
      });
    return [{ ...whole, options: [] }, ...held];
  });
  const outside = (Object.keys(places) as PlaceId[]).map((id) => ({
    id,
    title: text(places[id].title),
    section: text(places[id].way),
    summary: "",
    options: [],
  }));
  return [...own, ...outside];
}
