"use client";

/**
 * The reader's controls around the page, laid out as on Android and iOS (native `reader/ReaderBars.kt`,
 * `ReaderBottomBar.kt` and `ReaderRails.kt`). They all float over the page, which keeps its size when they show
 * or hide.
 *
 * - A phone held upright: the top bar, with the index at the right edge and the mode beside it, search and settings
 *   at the left; and a rounded toolbar floating at the foot, with the page slider at the right, the page number,
 *   «التمرير التلقائي» and «العرض», and «استماع» filled at the left end.
 * - A window at least 600 px wide, or a phone on its side ([useWindowShape] `rails`): the bars stand up as rails at
 *   the right and left edges, in small groups by what they are for, their lower ends at about three quarters of the
 *   height ([Rails]).
 * - With a mouse, round arrows at the outer edges of the page turn it.
 *
 * What runs over the page (the recitation dock, the automatic scroll) takes the foot in [SessionRow], which stays
 * while the bars hide.
 *
 * CSS (reader.css): `.reader-top`, `.reader-toolbar`, `.reader-side` (`.start` at the right, `.end` at the left),
 * each holding its `.reader-rail` groups,
 * `.reader-session`, `.page-arrow`; the variables `--reader-top` and `--reader-foot` (the room the bars take in a
 * compact window) and `--rail-room` (the room a rail takes at its edge), which text pages use as their padding.
 */
import {
  Slider,
  SliderControl,
  SliderIndicator,
  SliderThumb,
  SliderTrack,
  type SliderValueChangeDetails,
} from "@ui-sdk/react/slider";
import { Tooltip, TooltipContent, TooltipTrigger } from "@ui-sdk/react/tooltip";
import {
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  createLucideIcon,
  Library,
  List,
  type LucideIcon,
  Mic,
  Palette,
  Play,
  Search,
  Settings,
  ZoomIn,
  ZoomOut,
} from "lucide-react";
import { useTranslations } from "next-intl";
import {
  createContext,
  type KeyboardEvent,
  type ReactElement,
  type ReactNode,
  useContext,
  useEffect,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { AppMenuContent, AppMenuItem, Menu, MenuTrigger } from "@/components/menu";
import { formatNumber } from "@/lib/format";
import { type Mode, modeList, modes } from "./modes";
import { afterRelease, primaryPress } from "./pointers";
import { juzStep } from "./turns";
import type { Catalog, GoTo } from "./types";

const railsQuery = "(min-width: 600px), (orientation: landscape) and (max-height: 499.98px)";
const spreadQuery = "(orientation: landscape) and (min-width: 900px) and (min-height: 600px)";

function useMedia(query: string) {
  return useSyncExternalStore(
    (change) => {
      const list = matchMedia(query);
      list.addEventListener("change", change);
      return () => list.removeEventListener("change", change);
    },
    () => matchMedia(query).matches,
    () => false,
  );
}

/**
 * The shape of the window, for the layouts that follow it (native `designsystem/WindowShape.kt`).
 *
 * - `rails`: at least 600 px wide, or landscape and lower than 500 px (a phone on its side): the bars stand at the
 *   left and right edges as rails.
 * - `spread`: landscape and at least 900 × 600: reading and tajweed show two facing pages.
 */
export function useWindowShape(): { rails: boolean; spread: boolean } {
  return { rails: useMedia(railsQuery), spread: useMedia(spreadQuery) };
}

/** What the toolbar and the rails offer; `scroll` and `zoom` only where they apply. */
export interface ReaderActions {
  index: () => void;
  search: () => void;
  settings: () => void;
  display: () => void;
  listen: () => void;
  scroll?: () => void;
  voice?: { onClick: () => void; disabled: boolean };
  zoom?: { zoomed: boolean; toggle: () => void };
  /** A recitation or the automatic scroll runs: listening takes its lighter colours. */
  running: boolean;
}

/**
 * Which side the tooltips of a bar or a rail open on: away from the edge of the screen it stands at, so a tooltip
 * covers the page rather than the buttons beside its own.
 */
const TipSide = createContext<"top" | "bottom" | "inline-start" | "inline-end">("top");

/**
 * The name of an icon button, shown in a tooltip when a mouse rests on it or the keyboard reaches it. A tap only
 * presses the button. The tooltip names the button for screen readers too (`type="label"`), in place of its
 * `aria-label`, so they do not hear the name twice; the `aria-label` stays for the page before it hydrates.
 */
function Tip({ label, children }: { label: string; children: ReactElement }) {
  const side = useContext(TipSide);
  return (
    <Tooltip type="label">
      <TooltipTrigger render={children} />
      <TooltipContent side={side} sideOffset={6} className="chrome-tooltip">
        {label}
      </TooltipContent>
    </Tooltip>
  );
}

/** An icon alone with its name as a tooltip and for screen readers. */
function ChromeButton({
  icon: Icon,
  label,
  onClick,
  tint,
  disabled,
}: {
  disabled?: boolean;
  icon: LucideIcon;
  label: string;
  onClick: () => void;
  /** The primary colour of the top bar's buttons; the toolbar's are in the text colour. */
  tint?: boolean;
}) {
  return (
    <Tip label={label}>
      <button
        type="button"
        disabled={disabled}
        className={tint ? "icon-btn" : "icon-btn plain"}
        aria-label={label}
        onClick={onClick}
      >
        <Icon aria-hidden="true" />
      </button>
    </Tip>
  );
}

/** The action a bar or a rail is used for most: filled and squarer than the icons beside it. */
function MainButton({
  icon: Icon,
  label,
  onClick,
  running,
  filled,
}: {
  icon: LucideIcon;
  label: string;
  onClick: () => void;
  running?: boolean;
  /** Fills the icon's shape, as the play buttons of the recitation are. */
  filled?: boolean;
}) {
  return (
    <Tip label={label}>
      <button
        type="button"
        className="main-btn"
        data-running={running ? "" : undefined}
        aria-label={label}
        onClick={onClick}
      >
        <Icon aria-hidden="true" fill={filled ? "currentColor" : undefined} />
      </button>
    </Tip>
  );
}

/**
 * «التمرير التلقائي»: lines of text running down past an arrow, the page moving by itself rather than "go down"
 * (native `ic_auto_scroll.xml`). Drawn for the right-to-left page, the lines starting at the right: never turned.
 */
const AutoScroll = createLucideIcon("auto-scroll", [
  ["path", { d: "M11 6h9", key: "line-1" }],
  ["path", { d: "M11 11h9", key: "line-2" }],
  ["path", { d: "M15 16h5", key: "line-3" }],
  ["path", { d: "M6 4v15", key: "shaft" }],
  ["path", { d: "m3 16 3 3 3-3", key: "head" }],
]);

/**
 * «العرض»: a page with a half-filled circle, the look of the page (its theme, its paper) rather than settings in
 * general, which «الإعدادات» shows with its gear. Symmetric but for the filled half: never turned.
 */
const PageAppearance = createLucideIcon("page-appearance", [
  ["rect", { x: "4", y: "3", width: "16", height: "18", rx: "3.5", key: "page" }],
  ["circle", { cx: "12", cy: "12", r: "4", key: "dial" }],
  ["path", { d: "M12 8a4 4 0 0 1 0 8z", fill: "currentColor", key: "half" }],
]);

export function ModeIcon({ mode, className }: { mode: Mode; className?: string }) {
  const { icon: Icon, directional } = modes[mode];
  return (
    <Icon
      aria-hidden="true"
      className={`${directional ? "rtl:rotate-180" : ""} ${className ?? ""}`}
    />
  );
}

/**
 * The mode. As a title in the top bar it shows its name (in the tafsir mode only its icon, the chosen tafsirs beside
 * it say the rest) and opens the menu of the six modes, the chosen one ticked and filled. In a rail it is the mode and
 * the display in one button, its icon over a chevron, opening «القراءة والعرض» ([onSheet]): the modes and the display
 * in one sheet (native `ModeRailButton`). In the tajweed mushaf the key of the colours follows it, in the tafsir mode
 * the choice of tafsirs.
 */
export function ModeButton({
  mode,
  rail,
  tafsirTitle,
  onChoose,
  onTajweedKey,
  onPickTafsir,
  onMenu,
  onSheet,
}: {
  mode: Mode;
  rail?: boolean;
  /** Opens «القراءة والعرض», from the rail. */
  onSheet?: () => void;
  /** The names of the chosen tafsirs, beside the title in the tafsir mode. */
  tafsirTitle?: string;
  onChoose: (mode: Mode) => void;
  onTajweedKey: () => void;
  onPickTafsir: () => void;
  /** Whether the menu of the modes is open: the reader keeps its tip out of the way meanwhile. */
  onMenu?: (open: boolean) => void;
}) {
  const t = useTranslations("Reader");
  const name = t(mode);
  // The button, its menu with it, goes when the window crosses between the bars and the rails, and an open menu
  // does not say it closed then: the reader would keep its tip away for good.
  const latestOnMenu = useRef(onMenu);
  useEffect(() => {
    latestOnMenu.current = onMenu;
  });
  useEffect(() => () => latestOnMenu.current?.(false), []);
  const sheet = t("modeAndDisplayCurrent", { mode: name });
  return (
    <>
      {rail ? (
        <Tip label={sheet}>
          <button type="button" className="mode-rail" aria-label={sheet} onClick={onSheet}>
            <ModeIcon mode={mode} />
            <ChevronDown aria-hidden="true" className="mode-rail-chevron" />
          </button>
        </Tip>
      ) : (
        <Menu onOpenChange={(open) => onMenu?.(open)}>
          <Tip label={name}>
            <MenuTrigger aria-label={name} className="mode-title">
              <ModeIcon mode={mode} className={mode === "tafsir" ? "" : "max-[380px]:hidden"} />
              {mode !== "tafsir" && <span className="truncate">{name}</span>}
              <ChevronDown aria-hidden="true" className="mode-chevron" />
            </MenuTrigger>
          </Tip>
          <AppMenuContent side="bottom" align="start" className="w-64 rounded-3xl p-2">
            {modeList.map((value) => {
              const { summary } = modes[value];
              const chosen = mode === value;
              return (
                <AppMenuItem
                  key={value}
                  data-chosen={chosen ? "" : undefined}
                  className="mode-item"
                  onSelect={() => onChoose(value)}
                >
                  <ModeIcon mode={value} className="size-5" />
                  <span className="flex-1">
                    {t(value)}
                    {summary && <small className="block text-muted-foreground">{t(summary)}</small>}
                  </span>
                  {chosen && <Check aria-hidden="true" className="size-5" />}
                </AppMenuItem>
              );
            })}
          </AppMenuContent>
        </Menu>
      )}
      {mode === "tajweed" && (
        <ChromeButton icon={Palette} label={t("tajweedKey")} onClick={onTajweedKey} tint />
      )}
      {mode === "tafsir" &&
        (rail ? (
          <ChromeButton icon={Library} label={t("book")} onClick={onPickTafsir} tint />
        ) : (
          <button
            type="button"
            aria-label={t("book")}
            title={t("book")}
            className="min-h-11 min-w-0 truncate px-2 text-primary"
            onClick={onPickTafsir}
          >
            {tafsirTitle}
          </button>
        ))}
    </>
  );
}

/** The top bar of a compact window: the index at the right edge, the mode beside it, search and settings at the left. */
export function TopBar({
  visible,
  actions,
  mode,
}: {
  visible: boolean;
  actions: ReaderActions;
  /** The [ModeButton]. */
  mode: ReactNode;
}) {
  const t = useTranslations("Reader");
  return (
    <div className="reader-top" inert={!visible}>
      <TipSide value="bottom">
        <ChromeButton icon={List} label={t("index")} onClick={actions.index} tint />
        <div className="flex min-w-0 flex-1 items-center gap-1">{mode}</div>
        <ChromeButton icon={Search} label={t("search")} onClick={actions.search} tint />
        <ChromeButton icon={Settings} label={t("settings")} onClick={actions.settings} tint />
      </TipSide>
    </div>
  );
}

interface SliderProps {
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

/**
 * The page slider, page 1 at its right end (at the top when [vertical]), with a card naming the surahs, page and
 * juz while it is dragged. [children] are laid out around it by the bar or the rail that holds it.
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
function PageSlider({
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
  const names = catalog.surahs
    .filter((s) => s.page <= current && (s.end ?? 604) >= current)
    .map((s) => s.name);
  const label = t("page", { page: formatNumber(current) });
  const card = preview && (
    <div className="page-card settles" aria-hidden="true">
      <p className="truncate font-medium">{names.join(" · ")}</p>
      <p className="text-muted-foreground text-sm">
        {label} ·{" "}
        {t("juz", {
          juz: formatNumber(catalog.juz.findLast((j) => j.page <= current)?.juz ?? 1),
        })}
      </p>
    </div>
  );
  // Letting go, however the move ends: the slider reports no commit when the value is back where it started, and
  // its own keys and pointer are not the only ways to move it (the juz keys, a finger's scrub). Once per move.
  const commit = () => {
    scrub.current = undefined;
    stepping.current = undefined;
    const target = pending.current;
    if (target === undefined) return;
    show(undefined);
    // A step past an end, which comes back to the page shown, goes nowhere.
    if (target !== page) goTo(target);
  };
  const cancel = () => {
    scrub.current = undefined;
    stepping.current = undefined;
    show(undefined);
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
          <SliderIndicator className="page-slider-fill" />
          <SliderThumb className="page-slider-thumb" aria-label={t("go")} />
        </SliderTrack>
      </SliderControl>
    </Slider>
  );
  return children(slider, card, current);
}

/**
 * The page number beside the slider, which already says it to a screen reader. Over the rail's slider [short] reads
 * «ص ٢٩٣»: no bar around it says that the number is a page.
 */
function PageNumber({ page, short }: { page: number; short?: boolean }) {
  const t = useTranslations("Reader");
  return (
    <span className="page-label" aria-hidden="true">
      {short ? t("pageShort", { page: formatNumber(page) }) : formatNumber(page)}
    </span>
  );
}

/**
 * The buttons after the slider, in the toolbar and in the left rail. The rails leave out «العرض», which their mode's
 * button opens with the modes ([rail]).
 */
function Runs({ actions, rail }: { actions: ReaderActions; rail?: boolean }) {
  const t = useTranslations("Reader");
  return (
    <>
      {actions.scroll && (
        <ChromeButton icon={AutoScroll} label={t("autoScroll")} onClick={actions.scroll} />
      )}
      {actions.voice && <ChromeButton icon={Mic} label={t("voiceFollow")} {...actions.voice} />}
      {!rail && (
        <ChromeButton icon={PageAppearance} label={t("display")} onClick={actions.display} />
      )}
    </>
  );
}

/** The floating toolbar at the foot of a compact window. */
export function BottomToolbar({
  visible,
  actions,
  ...slider
}: SliderProps & { visible: boolean; actions: ReaderActions }) {
  const t = useTranslations("Reader");
  return (
    <div className="reader-foot" inert={!visible}>
      <PageSlider {...slider}>
        {(input, card, shown) => (
          <div className="reader-toolbar">
            {card}
            {input}
            <PageNumber page={shown} />
            <span className="toolbar-divider" />
            <Runs actions={actions} />
            <MainButton
              icon={Play}
              filled
              label={t("recite")}
              onClick={actions.listen}
              running={actions.running}
            />
          </div>
        )}
      </PageSlider>
    </div>
  );
}

/**
 * The rails of a wide or a short window, in small groups by what they are for (native `ReaderRails.kt`). At the right,
 * on the index's side: «البحث» and «الإعدادات» on their own at the top, which leave the page; below, the mode with the
 * display (the [ModeButton] of a rail, and what follows it) and «الفهرس» filled. At the left: «ص ١» over a vertical
 * slider, page 1 at the top, its card beside the rail; below, what runs on the page, «التمرير التلقائي», «تتبّع
 * التلاوة» and «استماع» filled.
 */
export function Rails({
  visible,
  actions,
  mode,
  ...slider
}: SliderProps & { visible: boolean; actions: ReaderActions; mode: ReactNode }) {
  const t = useTranslations("Reader");
  return (
    <>
      <div className="reader-side start" inert={!visible}>
        <TipSide value="inline-end">
          <div className="reader-rail">
            <ChromeButton icon={Search} label={t("search")} onClick={actions.search} tint />
            <ChromeButton icon={Settings} label={t("settings")} onClick={actions.settings} tint />
          </div>
          <div className="reader-rail">
            {mode}
            <MainButton icon={List} label={t("index")} onClick={actions.index} />
          </div>
        </TipSide>
      </div>
      <TipSide value="inline-start">
        <PageSlider {...slider} vertical>
          {(input, card, shown) => (
            <div className="reader-side end" inert={!visible}>
              <div className="reader-rail pages">
                {card}
                <PageNumber page={shown} short />
                {input}
              </div>
              <div className="reader-rail">
                {actions.zoom && (
                  <ChromeButton
                    icon={actions.zoom.zoomed ? ZoomOut : ZoomIn}
                    label={t(actions.zoom.zoomed ? "zoomOut" : "zoomIn")}
                    onClick={actions.zoom.toggle}
                  />
                )}
                <Runs actions={actions} rail />
                <MainButton
                  icon={Play}
                  filled
                  label={t("recite")}
                  onClick={actions.listen}
                  running={actions.running}
                />
              </div>
            </div>
          )}
        </PageSlider>
      </TipSide>
    </>
  );
}

/**
 * The previous and next page as round buttons at the outer edges of the page, for a mouse: a touch screen swipes.
 * The previous page is at the right, where a mushaf turns back.
 */
export function PageArrows({
  previous,
  next,
  visible,
  goTo,
}: {
  previous: number;
  next: number;
  visible: boolean;
  goTo: GoTo;
}) {
  const t = useTranslations("Reader");
  return (
    <>
      <Tip label={t("previous")}>
        <button
          type="button"
          className="page-arrow start"
          inert={!visible}
          disabled={previous < 1}
          aria-label={t("previous")}
          onClick={() => goTo(previous)}
        >
          <ChevronLeft className="rtl:rotate-180" aria-hidden="true" />
        </button>
      </Tip>
      <Tip label={t("next")}>
        <button
          type="button"
          className="page-arrow end"
          inert={!visible}
          disabled={next > 604}
          aria-label={t("next")}
          onClick={() => goTo(next)}
        >
          <ChevronRight className="rtl:rotate-180" aria-hidden="true" />
        </button>
      </Tip>
    </>
  );
}

/**
 * The controls of what runs over the page, the recitation or the automatic scroll: one floating row at the foot,
 * in place of the toolbar in a compact window and between the rails in a wide one. It stays while the bars hide.
 */
export function SessionRow({ children }: { children: ReactNode }) {
  return (
    <div className="reader-foot">
      <div className="reader-session settles">{children}</div>
    </div>
  );
}
