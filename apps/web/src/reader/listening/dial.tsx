import { useTranslations } from "next-intl";
import { useLayoutEffect, useRef } from "react";
import { formatNumber } from "@/lib/format";
import type { Catalog } from "../types";

// The needle stays put while the stations move. Browsing never interrupts playback.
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
  const strip = useRef<HTMLElement>(null);
  useLayoutEffect(() => {
    const el = strip.current;
    if (!el) return;
    const center = () =>
      el.children[current - 1]?.scrollIntoView({
        block: "nearest",
        inline: "center",
        behavior: "instant",
      });
    center();
    const observer = new ResizeObserver(center);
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
  return (
    <div className="listen-dial">
      <nav ref={strip} aria-label={t("stations")}>
        {catalog.surahs.map(({ surah, name }) => (
          <button
            type="button"
            key={surah}
            aria-current={current === surah}
            onClick={(e) => {
              e.currentTarget.scrollIntoView({ block: "nearest", inline: "center" });
              tune(surah);
            }}
          >
            <span>{formatNumber(surah)}</span>
            {name}
          </button>
        ))}
      </nav>
    </div>
  );
}
