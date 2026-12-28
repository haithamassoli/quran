import { useEffect, useState } from "react";
import { formatNumber } from "@/lib/format";

/**
 * Milliseconds left of [minutes]; `undefined` for a test without a clock. Time passes only while the page is in front:
 * a call or another tab takes nothing from the reader.
 */
export function useTimeLeft(minutes: number): number | undefined {
  const [left, setLeft] = useState(minutes * 60_000);
  const over = left <= 0;
  useEffect(() => {
    if (over) return;
    let since = document.hidden ? undefined : performance.now();
    const pass = () => {
      const now = performance.now();
      const passed = since === undefined ? 0 : now - since;
      since = document.hidden ? undefined : now;
      if (passed) setLeft((was) => Math.max(0, was - passed));
    };
    const timer = setInterval(pass, 1000);
    document.addEventListener("visibilitychange", pass);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", pass);
    };
  }, [over]);
  return minutes ? left : undefined;
}

const twoDigits = new Intl.NumberFormat("ar-u-nu-arab", { minimumIntegerDigits: 2 });
/** «٤:٠٥». */
export function clockText(milliseconds: number) {
  const seconds = Math.ceil(milliseconds / 1000);
  return `${formatNumber(Math.floor(seconds / 60))}:${twoDigits.format(seconds % 60)}`;
}
