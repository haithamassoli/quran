/**
 * The surah dial (native `listening/SurahDial.kt`): the gold needle stays in the middle while the 114 stations move
 * under it. Browsing never interrupts the recitation; tapping a station plays it, and the dial follows the
 * recitation when it moves on to the next surah.
 *
 * A screen reader hears one choice out of 114, each station an option and the one that plays selected. With a
 * keyboard, Tab lands on the station that plays, the arrows browse (left is the next surah, as the page reads) and
 * Enter or Space plays the focused one.
 */
import { useTranslations } from "next-intl";
import { type KeyboardEvent, useLayoutEffect, useRef } from "react";
import { formatNumber } from "@/lib/format";
import type { Catalog } from "../types";

const reducedMotion = () => matchMedia("(prefers-reduced-motion: reduce)").matches;

export function Dial({
  catalog,
  current,
  tune,
}: {
  catalog: Catalog;
  current: number;
  tune: (surah: number) => void;
}) {
  const t = useTranslations("Listening");
  const strip = useRef<HTMLDivElement>(null);
  const placed = useRef(false);
  useLayoutEffect(() => {
    const el = strip.current;
    if (!el) return;
    const center = (smooth: boolean) =>
      el.children[current - 1]?.scrollIntoView({
        block: "nearest",
        inline: "center",
        behavior: smooth ? "smooth" : "instant",
      });
    // The first time in place at once; then moving with the recitation, as the native dial animates.
    center(placed.current && !reducedMotion());
    placed.current = true;
    const observer = new ResizeObserver(() => center(false));
    observer.observe(el);
    // On a desktop mouse, use the vertical wheel to browse the horizontal strip.
    const scroll = (e: WheelEvent) => {
      if (Math.abs(e.deltaX) >= Math.abs(e.deltaY) || e.ctrlKey) return;
      e.preventDefault();
      el.scrollBy({ left: -Math.sign(e.deltaY) * (el.firstElementChild?.clientWidth ?? 0) });
    };
    el.addEventListener("wheel", scroll, { passive: false });
    return () => {
      observer.disconnect();
      el.removeEventListener("wheel", scroll);
    };
  }, [current]);
  const browse = (e: KeyboardEvent<HTMLButtonElement>, surah: number) => {
    const last = catalog.surahs.length;
    const target =
      e.key === "ArrowLeft"
        ? surah + 1
        : e.key === "ArrowRight"
          ? surah - 1
          : e.key === "Home"
            ? 1
            : e.key === "End"
              ? last
              : undefined;
    if (target === undefined || target < 1 || target > last) return;
    e.preventDefault();
    const station = strip.current?.children[target - 1];
    if (station instanceof HTMLElement) {
      station.focus({ preventScroll: true });
      station.scrollIntoView({
        block: "nearest",
        inline: "center",
        behavior: reducedMotion() ? "instant" : "smooth",
      });
    }
  };
  return (
    <div className="listen-dial">
      <div ref={strip} role="radiogroup" aria-label={t("stations")}>
        {catalog.surahs.map(({ surah, name }) => (
          // A native radio would play a surah at every arrow key: browsing the dial must never change the audio, so
          // the stations are buttons that say they are options and which one plays.
          // biome-ignore lint/a11y/useSemanticElements: see above.
          <button
            type="button"
            role="radio"
            key={surah}
            aria-checked={current === surah}
            tabIndex={current === surah ? 0 : -1}
            onKeyDown={(e) => browse(e, surah)}
            onClick={(e) => {
              e.currentTarget.scrollIntoView({ block: "nearest", inline: "center" });
              tune(surah);
            }}
          >
            <span className="listen-ticks" aria-hidden="true" />
            <span className="listen-station">{name}</span>
            <span className="listen-number">{formatNumber(surah)}</span>
          </button>
        ))}
      </div>
    </div>
  );
}
