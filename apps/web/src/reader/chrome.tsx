"use client";

/**
 * The reader's controls around the page, laid out as on Android and iOS (native `reader/ReaderBars.kt`,
 * `ReaderBottomBar.kt` and `ReaderRails.kt`). They all float over the page, which keeps its size when they show
 * or hide.
 *
 * - A phone held upright: the top bar, with the index at the right edge and the mode beside it, search and settings
 *   at the left; and a rounded toolbar floating at the foot, with the page slider at the right, the page number,
 *   «التمرير التلقائي» and «العرض», and «استماع» filled at the left end.
 * - A window at least 600 px wide, or a phone on its side ([useWindowShape] `rails`): both bars stand up as two
 *   rails at the right and left edges, their lower ends at about three quarters of the height.
 * - With a mouse, round arrows at the outer edges of the page turn it.
 *
 * What runs over the page (the recitation dock, the automatic scroll) takes the foot in [SessionRow], which stays
 * while the bars hide.
 *
 * CSS (reader.css): `.reader-top`, `.reader-toolbar`, `.reader-rail` (`.start` at the right, `.end` at the left),
 * `.reader-session`, `.page-arrow`; the variables `--reader-top` and `--reader-foot` (the room the bars take in a
 * compact window) and `--rail-room` (the room a rail takes at its edge), which text pages use as their padding.
 */
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@aywabayan/ui/components/dropdown-menu";
import {
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronsDown,
  Headphones,
  Library,
  List,
  type LucideIcon,
  Palette,
  Search,
  Settings,
  SlidersHorizontal,
  ZoomIn,
  ZoomOut,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useRef, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { type Mode, modeList, modes } from "./modes";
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
  zoom?: { zoomed: boolean; toggle: () => void };
  /** A recitation or the automatic scroll runs: listening takes its lighter colours. */
  running: boolean;
}

/** An icon alone with its name as a tooltip and for screen readers. */
function ChromeButton({
  icon: Icon,
  label,
  onClick,
  tint,
}: {
  icon: LucideIcon;
  label: string;
  onClick: () => void;
  /** The primary colour of the top bar's buttons; the toolbar's are in the text colour. */
  tint?: boolean;
}) {
  return (
    <button
      type="button"
      className={tint ? "icon-btn" : "icon-btn plain"}
      aria-label={label}
      title={label}
      onClick={onClick}
    >
      <Icon aria-hidden="true" />
    </button>
  );
}

/** The action a bar or a rail is used for most: filled and squarer than the icons beside it. */
function MainButton({
  icon: Icon,
  label,
  onClick,
  running,
}: {
  icon: LucideIcon;
  label: string;
  onClick: () => void;
  running?: boolean;
}) {
  return (
    <button
      type="button"
      className="main-btn"
      data-running={running ? "" : undefined}
      aria-label={label}
      title={label}
      onClick={onClick}
    >
      <Icon aria-hidden="true" />
    </button>
  );
}

function ModeIcon({ mode, className }: { mode: Mode; className?: string }) {
  const { icon: Icon, directional } = modes[mode];
  return (
    <Icon
      aria-hidden="true"
      className={`${directional ? "rtl:rotate-180" : ""} ${className ?? ""}`}
    />
  );
}

/**
 * The mode, which opens the menu of the six modes, the chosen one ticked and filled. As a title in the top bar it
 * shows its name (in the tafsir mode only its icon, the chosen tafsirs beside it say the rest); in a rail its icon.
 * In the tajweed mushaf the key of the colours follows it, in the tafsir mode the choice of tafsirs.
 */
export function ModeButton({
  mode,
  rail,
  tafsirTitle,
  onChoose,
  onTajweedKey,
  onPickTafsir,
  onMenu,
}: {
  mode: Mode;
  rail?: boolean;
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
  return (
    <>
      <DropdownMenu onOpenChange={(open) => onMenu?.(open)}>
        <DropdownMenuTrigger
          aria-label={name}
          title={name}
          className={rail ? "icon-btn tonal" : "mode-title"}
        >
          <ModeIcon mode={mode} className={rail || mode === "tafsir" ? "" : "max-[380px]:hidden"} />
          {!rail && mode !== "tafsir" && <span className="truncate">{name}</span>}
          {!rail && <ChevronDown aria-hidden="true" className="mode-chevron" />}
        </DropdownMenuTrigger>
        <DropdownMenuContent
          side={rail ? "inline-end" : "bottom"}
          align={rail ? "center" : "start"}
          className="w-64 rounded-3xl p-2"
        >
          {modeList.map((value) => {
            const { summary } = modes[value];
            const chosen = mode === value;
            return (
              <DropdownMenuItem
                key={value}
                data-chosen={chosen ? "" : undefined}
                className="mode-item"
                onClick={() => onChoose(value)}
              >
                <ModeIcon mode={value} className="size-5" />
                <span className="flex-1">
                  {t(value)}
                  {summary && <small className="block text-muted-foreground">{t(summary)}</small>}
                </span>
                {chosen && <Check aria-hidden="true" className="size-5" />}
              </DropdownMenuItem>
            );
          })}
        </DropdownMenuContent>
      </DropdownMenu>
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
      <ChromeButton icon={List} label={t("index")} onClick={actions.index} tint />
      <div className="flex min-w-0 flex-1 items-center gap-1">{mode}</div>
      <ChromeButton icon={Search} label={t("search")} onClick={actions.search} tint />
      <ChromeButton icon={Settings} label={t("settings")} onClick={actions.settings} tint />
    </div>
  );
}

interface SliderProps {
  page: number;
  catalog: Catalog;
  goTo: GoTo;
}

/**
 * The page slider, page 1 at its right end (at the top when [vertical]), with a card naming the surahs, page and
 * juz while it is dragged. [children] are laid out around it by the bar or the rail that holds it.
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
  const names = catalog.surahs
    .filter((s) => s.page <= current && (s.end ?? 604) >= current)
    .map((s) => s.name);
  const label = t("page", { page: formatNumber(current) });
  const filled = `${((current - 1) / 603) * 100}%`;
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
  const commit = (value: number) => {
    goTo(value);
    setPreview(undefined);
  };
  const slider = (
    <input
      type="range"
      min="1"
      max="604"
      className={vertical ? "page-slider vertical" : "page-slider"}
      style={{
        background: vertical
          ? `linear-gradient(to bottom, var(--primary) ${filled}, var(--track) 0) center/.375rem 100% no-repeat`
          : `linear-gradient(to left, var(--primary) ${filled}, var(--track) 0) center/100% .375rem no-repeat`,
      }}
      value={current}
      aria-label={t("go")}
      aria-valuetext={label}
      aria-orientation={vertical ? "vertical" : undefined}
      onChange={(e) => setPreview(e.target.valueAsNumber)}
      onPointerUp={(e) => commit(e.currentTarget.valueAsNumber)}
      onPointerCancel={() => setPreview(undefined)}
      onKeyUp={(e) => commit(e.currentTarget.valueAsNumber)}
    />
  );
  return children(slider, card, current);
}

/** The page number beside the slider, which already says it to a screen reader. */
function PageNumber({ page }: { page: number }) {
  return (
    <span className="page-label" aria-hidden="true">
      {formatNumber(page)}
    </span>
  );
}

/** The buttons after the slider, in the toolbar and in the left rail. */
function Runs({ actions }: { actions: ReaderActions }) {
  const t = useTranslations("Reader");
  return (
    <>
      {actions.scroll && (
        <ChromeButton icon={ChevronsDown} label={t("autoScroll")} onClick={actions.scroll} />
      )}
      <ChromeButton icon={SlidersHorizontal} label={t("display")} onClick={actions.display} />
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
              icon={Headphones}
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
 * The two rails of a wide or a short window. The right one, on the index's side: «الإعدادات», «البحث», the mode and
 * «الفهرس» filled. The left one: the page number over a vertical slider, page 1 at the top, its card beside the
 * rail, then «التمرير التلقائي», «العرض» and «استماع» filled.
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
      <div className="reader-rail start" inert={!visible}>
        <ChromeButton icon={Settings} label={t("settings")} onClick={actions.settings} tint />
        <ChromeButton icon={Search} label={t("search")} onClick={actions.search} tint />
        {mode}
        <MainButton icon={List} label={t("index")} onClick={actions.index} />
      </div>
      <PageSlider {...slider} vertical>
        {(input, card, shown) => (
          <div className="reader-rail end" inert={!visible}>
            {card}
            <PageNumber page={shown} />
            {input}
            <span className="toolbar-divider" />
            {actions.zoom && (
              <ChromeButton
                icon={actions.zoom.zoomed ? ZoomOut : ZoomIn}
                label={t(actions.zoom.zoomed ? "zoomOut" : "zoomIn")}
                onClick={actions.zoom.toggle}
              />
            )}
            <Runs actions={actions} />
            <MainButton
              icon={Headphones}
              label={t("recite")}
              onClick={actions.listen}
              running={actions.running}
            />
          </div>
        )}
      </PageSlider>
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
      <button
        type="button"
        className="page-arrow start"
        inert={!visible}
        disabled={previous < 1}
        aria-label={t("previous")}
        title={t("previous")}
        onClick={() => goTo(previous)}
      >
        <ChevronLeft className="rtl:rotate-180" aria-hidden="true" />
      </button>
      <button
        type="button"
        className="page-arrow end"
        inert={!visible}
        disabled={next > 604}
        aria-label={t("next")}
        title={t("next")}
        onClick={() => goTo(next)}
      >
        <ChevronRight className="rtl:rotate-180" aria-hidden="true" />
      </button>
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
