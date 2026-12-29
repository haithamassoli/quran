/** The days (days.ts) of the reader's plans, «حفظي» and «وردي»: how they are named, and how one is chosen. */

export const dayDate = (day: number, options: Intl.DateTimeFormatOptions) =>
  new Date(day * 86400000).toLocaleDateString("ar-u-nu-arab", { timeZone: "UTC", ...options });
const yearOf = (day: number) => new Date(day * 86400000).getUTCFullYear();
/** «٢٧ ديسمبر», with its year where the reader would take it for a day of the year of [near]. */
export const dateNear = (day: number, near: number, options?: Intl.DateTimeFormatOptions) =>
  dayDate(day, {
    ...options,
    day: "numeric",
    month: "long",
    ...(yearOf(day) === yearOf(near) ? {} : { year: "numeric" }),
  });
/** «الأحد», 0 for Sunday. */
export const weekdayName = (weekday: number) => dayDate(3 + weekday, { weekday: "long" });
/** The week starts on Saturday here: Sunday is the second of its days. */
export const weekOrder = [6, 0, 1, 2, 3, 4, 5];

/** The days of the week a plan is for, 0 for Sunday, each by its [initial]. */
export function Weekdays({
  days,
  initial,
  onChange,
}: {
  days: number[];
  initial: (weekday: number) => string;
  onChange: (days: number[]) => void;
}) {
  return (
    <div className="plan-days">
      {weekOrder.map((weekday) => {
        const on = days.includes(weekday);
        return (
          <button
            key={weekday}
            type="button"
            aria-label={weekdayName(weekday)}
            aria-pressed={on}
            // A plan without a day would never have a portion: pausing says that better.
            disabled={on && days.length === 1}
            onClick={() =>
              onChange(on ? days.filter((day) => day !== weekday) : [...days, weekday].sort())
            }
          >
            {initial(weekday)}
          </button>
        );
      })}
    </div>
  );
}

const isoDay = (day: number) => new Date(day * 86400000).toISOString().slice(0, 10);

/** The calendar of the browser to choose a day, no earlier than [from]. */
export function DayInput({
  id,
  day,
  from,
  required,
  onChange,
}: {
  id: string;
  day: number;
  from: number;
  required?: boolean;
  onChange: (day: number) => void;
}) {
  return (
    <input
      id={id}
      type="date"
      required={required}
      className="plan-date"
      min={isoDay(from)}
      value={isoDay(day)}
      onChange={(e) => {
        // An emptied field keeps the day it had.
        const chosen = Date.parse(e.target.value);
        if (!Number.isNaN(chosen)) onChange(chosen / 86400000);
      }}
    />
  );
}
