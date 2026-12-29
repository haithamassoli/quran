/**
 * «حجم الصفحة»: how large the mushaf's page stands beside the rails, in both motions of the pages (reader.tsx). The
 * page whole, as wide as the rails leave it and scrolled through, or two facing pages, which turn.
 *
 * It is for this visit alone. Until the reader chooses, the window does: a phone on its side opens enlarged, as its
 * height would leave a page too small to read, and a wide one shows facing pages with «أفقية».
 */
import { Columns2, File, type LucideIcon, Maximize } from "lucide-react";
import { type ReactNode, useLayoutEffect, useRef, useState } from "react";

export type PageSize = "whole" | "enlarged" | "facing";
export const pageSizes = {
  whole: { icon: File, name: "sizeWhole" },
  enlarged: { icon: Maximize, name: "sizeEnlarged" },
  facing: { icon: Columns2, name: "sizeFacing" },
} as const satisfies Record<PageSize, { icon: LucideIcon; name: string }>;

/** Below this the enlarged page would look as the whole one does, and cost its last lines. */
const WORTH = 1.1;
const enlarges = (whole: number, enlarged: number) => enlarged >= whole * WORTH;

/**
 * Whether the enlarged page is noticeably wider than the whole one in this window, measured on the two as reader.css
 * lays them out, and what measures them, for the reader to draw while there is a size to choose ([asked]). True until
 * they are measured, before the first paint.
 */
export function useEnlarges(asked: boolean): [boolean, ReactNode] {
  const [worth, setWorth] = useState(true);
  const whole = useRef<HTMLDivElement>(null);
  const enlarged = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    if (!asked) return;
    const pages = [whole.current, enlarged.current];
    const measure = () => {
      const [a, b] = pages.map((page) => page?.getBoundingClientRect().width);
      if (a && b) setWorth(enlarges(a, b));
    };
    measure();
    const observer = new ResizeObserver(measure);
    for (const page of pages) if (page) observer.observe(page);
    return () => observer.disconnect();
  }, [asked]);
  return [
    worth,
    asked && (
      <div key="sizes" aria-hidden="true">
        <div className="continuous-probe">
          <div className="mushaf" ref={whole} />
        </div>
        <div className="continuous-probe" data-enlarged>
          <div className="mushaf" ref={enlarged} />
        </div>
      </div>
    ),
  ];
}
