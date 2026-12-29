/** The shapes shared/core sends for the reminders (shared/core/src/commonMain/kotlin/reminders), as JSON. */

/** Some time after a prayer, 0 for Fajr, or at the minute of the day without one. */
export interface Time {
  prayer: number | null;
  minute: number;
}

/** What the reader chose. The phones have more fields, for sounds and widgets, which stay as they came. */
export interface Settings {
  city: string;
  device: { latitude: number; longitude: number; zone: string; atMillis: number } | null;
  method: string;
  customFajr: number;
  customIsha: number;
  hanafi: boolean;
  /** Minutes, Fajr to Isha. */
  adjustments: number[];
  iqama: number[];
  jumuah: boolean;
  /** 0 for Fajr. */
  prayers: number[];
  beforeMinutes: number;
  iqamaAlert: boolean;
  morning: boolean;
  evening: boolean;
  afterPrayer: boolean;
  dailyCount: number;
  dailyKinds: string[];
  night: boolean;
  friday: boolean;
  portion: boolean;
  portionPrayer: number | null;
  portionMinute: number;
  wird: boolean;
  wirdPrayer: number | null;
  wirdMinute: number;
  /** The surahs with a time of their own; `null` for one the reader put together with the other wirds. */
  wirdSurahs: Record<string, Time | null>;
}

/** What the records of «وردي» and «حفظي» say of the coming days: worked out for each plan, and not stored. */
export interface Known {
  portionDays: number[];
  portionDoneDay: number | null;
  wirdDays: { day: number; body: string; part: string }[];
  quietUntil: number | null;
}

/** What the wirds that share the [part] of a day ask for on it. */
export interface Ask {
  day: number;
  part: string;
  open: boolean;
  stands: import("../wird/model").Stand[];
}

type Kind = "adhan" | "around_prayer" | "dhikr" | "portion" | "wird";

export interface Event {
  atMillis: number;
  title: string;
  body: string;
  kind: Kind;
}

export interface Prayer {
  atMillis: number;
  name: string;
  time: string;
  iqamaTime: string;
}

export interface Place {
  name: string | null;
  country: string | null;
  latitude: number;
  longitude: number;
}

/** Whether anything is to be reminded of. */
export const isOn = (s: Settings) =>
  s.prayers.length > 0 ||
  s.morning ||
  s.evening ||
  s.afterPrayer ||
  s.dailyCount > 0 ||
  s.night ||
  s.friday ||
  s.portion ||
  s.wird;
