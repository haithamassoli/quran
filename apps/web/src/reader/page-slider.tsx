import {
  Slider,
  SliderControl,
  SliderThumb,
  SliderTrack,
  type SliderValueChangeDetails,
} from "@ui-sdk/react/slider";
import { useTranslations } from "next-intl";
import { type CSSProperties, type KeyboardEvent, type ReactNode, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { afterRelease, primaryPress } from "./pointers";
import { juzStep } from "./turns";
import type { Catalog, GoTo } from "./types";

export interface SliderProps {
  page: number;
  catalog: Catalog;
  goTo: GoTo;
}

// How far one pixel of a finger's drag moves the page slider, as a share of the pages the track holds per pixel: the
// whole Quran along a track of a few hundred pixels, at first; less once the finger has moved off the track, as far
// as it went (by about a finger's width each time), so that it can land on the page it wants.
function scrubGain(off: number) {
  if (off < 48) return 1;
  if (off < 96) return 1 / 2;
  if (off < 144) return 1 / 4;
  return 1 / 10;
}

/** The surahs on page [n], the first one first: a page can hold the end of one and the start of the next. */
export function surahsOn(catalog: Catalog, n: number) {
  return catalog.surahs.filter((s) => s.page <= n && (s.end ?? 604) >= n);
}

/** The surahs on page [page] over the page and its juz, as the slider's card and the toolbar's navigator show them. */
export function PagePlace({ catalog, page }: { catalog: Catalog; page: number }) {
  const t = useTranslations("Reader");
  return (
    <>
      <p className="page-place-surahs">
        {surahsOn(catalog, page)
          .map((s) => s.name)
          .join(" · ")}
      </p>
      <p className="page-place-page">
        {t("page", { page: formatNumber(page) })} ·{" "}
        {t("juz", {
          juz: formatNumber(catalog.juz.findLast((j) => j.page <= page)?.juz ?? 1),
        })}
      </p>
    </>
  );
}

/**
 * The page slider, page 1 at its right end (at the top when [vertical]), with a card naming the surahs, page and
 * juz while it is dragged (the rail shows it beside itself; the toolbar's navigator names them in place).
 * [children] are laid out around it by the bar or the rail that holds it.
 *
 * A `Slider` of @ui-sdk/react. Its vertical axis grows upward, and the rail's runs from page 1 at the top as on
 * Android and iOS: the vertical slider holds the page negated, and says the page itself to a screen reader. Its
 * range runs one step past each end, so that a screen reader's step can leave page 1 and page 604 there (see
 * `onValueChange`); the slider's own values past the ends stand for the end pages. Only
 * letting go goes to the page. Its keys: the arrows step one page, Page Up and Page Down a juz (back to the start
 * of the juz first), Home and End to the first and the last page.
 *
 * A finger does not move the thumb to where it presses: the track holds 604 pages in a few hundred pixels, so the
 * thumb follows the finger's movement instead, from where it was, and more slowly once the finger moves off the
 * track ([scrubGain]), as a phone's media slider does. A mouse presses where it wants.
 */
export function PageSlider({
  page,
  catalog,
  goTo,
  vertical,
  children,
}: SliderProps & {
  vertical?: boolean;
  children: (slider: ReactNode, card: ReactNode, shown: number) => ReactNode;
}) {
  const t = useTranslations("Reader");
  const [preview, setPreview] = useState<number>();
  const current = preview ?? page;
  // The preview as it is now, set with it: a key, a pointer or a screen reader can end the move before the preview
  // has rendered, and letting go must go to the page it reached, not to the one of the last render.
  const pending = useRef<number | undefined>(undefined);
  const show = (next: number | undefined) => {
    if (next !== undefined) next = Math.min(604, Math.max(1, next));
    pending.current = next;
    setPreview(next);
  };
  const track = useRef<HTMLDivElement>(null);
  // A finger's drag: the page it has reached, unrounded, and where the finger was along the track.
  const scrub = useRef<{ page: number; along: number } | undefined>(undefined);
  // The key that moved the slider by our own steps, whose release goes to the page.
  const stepping = useRef<string | undefined>(undefined);
  const sign = vertical ? -1 : 1;
  const card = preview && (
    <div className="page-card settles" aria-hidden="true">
      <PagePlace catalog={catalog} page={current} />
    </div>
  );
  const cancel = () => {
    scrub.current = undefined;
    stepping.current = undefined;
    show(undefined);
  };
  // Letting go, however the move ends: the slider reports no commit when the value is back where it started, and
  // its own keys and pointer are not the only ways to move it (the juz keys, a finger's scrub). Once per move.
  const commit = () => {
    const target = pending.current;
    cancel();
    // A step past an end, which comes back to the page shown, goes nowhere.
    if (target !== undefined && target !== page) goTo(target);
  };
  const onValueChange = (value: number, details: SliderValueChangeDetails) => {
    const { event, reason } = details;
    if (reason === "accessibility-adjust") {
      // A screen reader's step, committed at once. The rail holds the page negated: its increment, which says the
      // next page, raises the value towards page 1, so the step is turned around before it goes to a page. The
      // input it comes through stops at its range, which is why the rail's goes one step past page 1 and 604.
      details.cancel();
      const from = pending.current ?? page;
      show(vertical ? 2 * from - value * sign : value);
      commit();
      return;
    }
    const box = track.current?.getBoundingClientRect();
    if (
      !(event instanceof PointerEvent) ||
      event.pointerType !== "touch" ||
      (reason !== "track-press" && reason !== "drag") ||
      !box
    ) {
      show(value * sign);
      return;
    }
    details.cancel();
    const along = vertical ? event.clientY : event.clientX;
    const off = vertical
      ? Math.abs(event.clientX - (box.left + box.width / 2))
      : Math.abs(event.clientY - (box.top + box.height / 2));
    const last = scrub.current;
    if (!last) {
      // The press, on the track or on the thumb: it moves nothing.
      scrub.current = { page: pending.current ?? page, along };
      return;
    }
    // Down the rail, and to the left along the bar that reads from the right, are the later pages.
    const moved = vertical ? along - last.along : last.along - along;
    const perPixel = 603 / (vertical ? box.height : box.width);
    const reached = Math.min(604, Math.max(1, last.page + moved * perPixel * scrubGain(off)));
    scrub.current = { page: reached, along };
    show(Math.round(reached));
  };
  const onKeyDown = (e: KeyboardEvent) => {
    const starts = catalog.juz.map((j) => j.page);
    const target =
      e.key === "Home"
        ? 1
        : e.key === "End"
          ? 604
          : e.key === "PageDown" || e.key === "PageUp"
            ? juzStep(starts, pending.current ?? page, e.key === "PageDown")
            : undefined;
    if (e.key === "Escape" && pending.current !== undefined) {
      // The slider puts its own value back, after this, as a change of the drag it ends: the preview it would
      // show is cleared once it has.
      cancel();
      setTimeout(cancel);
      return;
    }
    if (target === undefined) return;
    // Before the slider's own keys, which would step ten pages and, on the rail, take Home to the bottom.
    e.preventDefault();
    e.stopPropagation();
    stepping.current = e.key;
    show(target);
  };
  const slider = (
    <Slider
      className="page-slider"
      // Where the thumb stands from the end page 1 is at, for the two parts of the track (reader.css).
      style={{ "--fraction": vertical ? current / 605 : (current - 1) / 603 } as CSSProperties}
      orientation={vertical ? "vertical" : "horizontal"}
      thumbAlignment="edge"
      min={vertical ? -605 : 1}
      max={vertical ? 0 : 604}
      value={current * sign}
      format={(value) =>
        t("page", { page: formatNumber(Math.min(604, Math.max(1, Math.abs(value)))) })
      }
      onValueChange={onValueChange}
      onValueCommit={commit}
      // A move ends with the pointer, wherever it goes up, after the slider has taken its last move.
      onPointerDownCapture={(e) => {
        // A second finger, which the slider ignores, ends nothing: the first is still dragging.
        if (!primaryPress(e.nativeEvent)) return;
        scrub.current = undefined;
        afterRelease(e.nativeEvent, commit);
      }}
      onKeyDownCapture={onKeyDown}
      onKeyUp={(e) => {
        if (e.key === stepping.current) commit();
      }}
      // Or with the focus: a key held while Tab leaves is never released here.
      onBlur={(e) => {
        if (!e.currentTarget.contains(e.relatedTarget)) commit();
      }}
    >
      <SliderControl className="page-slider-control">
        <SliderTrack ref={track} className="page-slider-track">
          <SliderThumb className="page-slider-thumb" aria-label={t("go")} />
        </SliderTrack>
      </SliderControl>
    </Slider>
  );
  return children(slider, card, current);
}
