import { useEffect, useState } from "react";

/** Days since 1970-01-01 by the reader's own calendar, across daylight saving too: the days of «حفظي» and «وردي». */
export function dayNumber(date = new Date()) {
  return Date.UTC(date.getFullYear(), date.getMonth(), date.getDate()) / 86400000;
}

/** Today's number; it follows a page left open past midnight. */
export function useToday() {
  const [today, setToday] = useState(dayNumber);
  useEffect(() => {
    const follow = () => setToday(dayNumber());
    const id = window.setInterval(follow, 30000);
    // A tab in the background may not have run the timer for hours.
    document.addEventListener("visibilitychange", follow);
    return () => {
      clearInterval(id);
      document.removeEventListener("visibilitychange", follow);
    };
  }, []);
  return today;
}
