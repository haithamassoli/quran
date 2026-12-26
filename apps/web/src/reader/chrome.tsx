"use client";

/**
 * The reader's controls around the page, laid out as on Android and iOS (native `reader/ReaderBars.kt`,
 * `ReaderBottomBar.kt` and `ReaderRails.kt`). They all float over the page, which keeps its size when they show
 * or hide.
 *
 * - A phone held upright: the top bar, with the index at the right edge and the mode beside it, search and settings
 *   at the left; and at the foot a rounded toolbar with «استماع» beside it as a button of its own, at the left
 *   ([BottomToolbar]). The toolbar holds the page and its first surah at the right, which open the way to another
 *   surah or page above it ([Navigator]), and «الأدوات» at the left, which stacks what else runs on the page above
 *   it: «التمرير التلقائي», «تتبّع قراءتي» and «العرض».
 * - A window at least 600 px wide, or a phone on its side (window-shape.ts `rails`): the bars stand up as rails at
 *   the right and left edges, in small groups by what they are for, their lower ends at about three quarters of the
 *   height ([Rails]).
 * - With a mouse, round arrows at the outer edges of the page turn it.
 *
 * What runs over the page (the recitation dock, the automatic scroll, the voice follow) floats in a row of its
 * own (reader.tsx `SessionRow`): above
 * the toolbar of a compact window while the bars show, at the foot once they hide, and between the rails in a wide
 * window. The recitation takes «استماع»'s place: the button shrinks away and its shape moves into the dock's play
 * button (listen-morph.ts).
 *
 * CSS (reader.css): `.reader-top`, `.reader-foot` (`.session` for the session's own), `.toolbar-row` with
 * `.reader-toolbar` and `.listen-fab`, `.surah-navigator`, `.tools-menu`, `.reader-side` (`.start` at the right,
 * `.end` at the left), each holding its `.reader-rail` groups, `.reader-session`, `.page-arrow`; the variables
 * `--reader-top` and `--reader-foot` (the room the bars take in a compact window) and `--rail-room` (the room a rail
 * takes at its edge), which text pages use as their padding.
 */
import { Tooltip, TooltipContent, TooltipTrigger } from "@ui-sdk/react/tooltip";
import {
  BookOpenCheck,
  CalendarCheck,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronsDownUp,
  ChevronsUpDown,
  createLucideIcon,
  Ellipsis,
  Library,
  type LucideIcon,
  Mic,
  Palette,
  Play,
  Search,
  Settings,
  X,
  ZoomIn,
  ZoomOut,
} from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type ComponentProps,
  type CSSProperties,
  createContext,
  type ReactElement,
  type ReactNode,
  type Ref,
  type RefObject,
  useContext,
  useEffect,
  useEffectEvent,
  useId,
  useLayoutEffect,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { IndexIcon } from "@/components/index-icon";
import { AppMenuContent, AppMenuItem, Menu, MenuTrigger } from "@/components/menu";
import { formatNumber } from "@/lib/format";
import { type Mode, modeList, modes } from "./modes";
import { PagePlace, PageSlider, type SliderProps, surahsOn } from "./page-slider";
import { FocusDot } from "./tajweed/dot";
import { focusStore } from "./tajweed/focus";
import { surahStep } from "./turns";
import type { GoTo } from "./types";

/** What the toolbar and the rails offer; `scroll` and `zoom` only where they apply. */
export interface ReaderActions {
  index: () => void;
  search: () => void;
  settings: () => void;
  display: () => void;
  hifz: () => void;
  wird: () => void;
  /**
   * The chip of «وردي» in the toolbar, or for a rail ([rail]), [instead] when there is no wird to show today; none for a
   * reader without a record of it.
   */
  wirdChip?: (rail: boolean, instead?: ReactNode) => ReactNode;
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
 * Whether the tooltips of a bar hold back an opening for [reason] for now: its buttons moved under a pointer that
 * did not ([BottomToolbar]).
 */
const HushTips = createContext<(reason: string) => boolean>(() => false);

/**
 * The name of an icon button, shown in a tooltip when a mouse rests on it or the keyboard reaches it. A tap only
 * presses the button. The tooltip names the button for screen readers too (`type="label"`), in place of its
 * `aria-label`, so they do not hear the name twice; the `aria-label` stays for the page before it hydrates. With
 * [describes] it is the description of a button named by what it shows.
 */
function Tip({
  label,
  describes,
  children,
}: {
  label: string;
  /** Says what the button does beside the name it has of its own, which it keeps. */
  describes?: boolean;
  children: ReactElement;
}) {
  const side = useContext(TipSide);
  const hushed = useContext(HushTips);
  return (
    <Tooltip
      type={describes ? "description" : "label"}
      onOpenChange={(open, details) => {
        if (open && hushed(details.reason)) details.cancel();
      }}
    >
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
  badge,
}: {
  disabled?: boolean;
  /** At the icon's corner. */
  badge?: ReactNode;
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
        {badge}
      </button>
    </Tip>
  );
}

/**
 * The palette beside the mode, which opens the key of the tajweed colours. While the page colours one rule alone, a dot
 * in its colour stands on the palette and its name says so: most pages have no «مدّ لازم», and a page all in ink would
 * otherwise look like a failure.
 */
function TajweedKeyButton({ onClick }: { onClick: () => void }) {
  const t = useTranslations("Reader");
  const names = useTranslations("Tajweed");
  const focus = useSyncExternalStore(focusStore.subscribe, focusStore.snapshot);
  const focused = focus !== "all";
  return (
    <ChromeButton
      icon={Palette}
      label={
        focused ? names("focused", { key: t("tajweedKey"), rule: names(focus) }) : t("tajweedKey")
      }
      onClick={onClick}
      tint
      badge={focused && <FocusDot key={focus} focus={focus} className="tajweed-badge" />}
    />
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
 * The mode. As a title in the top bar it shows its name (in the tafsir mode only its icon, the chosen tafsirs beside
 * it say the rest) and opens the menu of the six modes, the chosen one ticked and filled. In a rail its icon stands
 * over a chevron, and the menu opens beside the rail (native `ModeRailButton`). In the tajweed mushaf the key of the
 * colours follows it, in the tafsir mode the choice of tafsirs.
 */
function ModeButton({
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
  onMenu: (open: boolean) => void;
}) {
  const t = useTranslations("Reader");
  const name = t(mode);
  // The button, its menu with it, goes when the window crosses between the bars and the rails, and an open menu
  // does not say it closed then: the reader would keep its tip away for good.
  const onGone = useEffectEvent(() => onMenu(false));
  useEffect(() => () => onGone(), []);
  // A name alone would not say what the lone icon of a rail is.
  const label = rail ? t("modeCurrent", { mode: name }) : name;
  return (
    <>
      <Menu onOpenChange={(open) => onMenu(open)}>
        <Tip label={label}>
          <MenuTrigger aria-label={label} className={rail ? "mode-rail" : "mode-title"}>
            <ModeIcon
              mode={mode}
              className={rail || mode === "tafsir" ? "" : "max-[380px]:hidden"}
            />
            {!rail && mode !== "tafsir" && <span className="truncate">{name}</span>}
            <ChevronDown
              aria-hidden="true"
              className={rail ? "mode-rail-chevron" : "mode-chevron"}
            />
          </MenuTrigger>
        </Tip>
        <AppMenuContent
          side={rail ? "inline-end" : "bottom"}
          align={rail ? "end" : "start"}
          sideOffset={rail ? 12 : undefined}
          className="w-64 rounded-3xl p-2"
        >
          {modeList.map((value) => {
            const { summary } = modes[value];
            const chosen = mode === value;
            return (
              <AppMenuItem
                key={value}
                data-chosen={chosen ? "" : undefined}
                className="mode-item py-1"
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
      {mode === "tajweed" && <TajweedKeyButton onClick={onTajweedKey} />}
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
function TopBar({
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
        <ChromeButton icon={IndexIcon} label={t("index")} onClick={actions.index} tint />
        <div className="flex min-w-0 flex-1 items-center gap-1">{mode}</div>
        <ChromeButton icon={Search} label={t("search")} onClick={actions.search} tint />
        <ChromeButton icon={Settings} label={t("settings")} onClick={actions.settings} tint />
      </TipSide>
    </div>
  );
}

/** The page number over the rail's slider, which already says it to a screen reader: «ص ٢٩٣». */
function PageNumber({ page }: { page: number }) {
  const t = useTranslations("Reader");
  return (
    <span className="page-label" aria-hidden="true">
      {t("pageShort", { page: formatNumber(page) })}
    </span>
  );
}

interface Tool {
  key: "hifz" | "wird" | "scroll" | "voice" | "display";
  icon: LucideIcon;
  label: string;
  onClick: () => void;
  disabled?: boolean;
}

/**
 * What runs on the page besides the recitation, in the order the toolbar's «الأدوات» stacks them from the top and the
 * left rail lists them.
 */
function useTools(actions: ReaderActions): Tool[] {
  const t = useTranslations("Reader");
  const tools: Tool[] = [
    { key: "hifz", icon: CalendarCheck, label: t("hifz"), onClick: actions.hifz },
    { key: "wird", icon: BookOpenCheck, label: t("wird"), onClick: actions.wird },
  ];
  if (actions.scroll)
    tools.push({
      key: "scroll",
      icon: AutoScroll,
      label: t("autoScroll"),
      onClick: actions.scroll,
    });
  if (actions.voice)
    tools.push({ key: "voice", icon: Mic, label: t("voiceFollow"), ...actions.voice });
  tools.push({
    key: "display",
    icon: PageAppearance,
    label: t("display"),
    onClick: actions.display,
  });
  return tools;
}

/** What the toolbar has opened above itself. */
type Opened = "navigator" | "tools" | undefined;

/**
 * Above the toolbar, opened by its surah chip: the surah before and the surah after around the surahs of the page,
 * its page and juz, over the page slider. The middle follows the slider's thumb while it is dragged, so the slider
 * needs no card of its own here.
 * The surah before and after are those of [surahStep].
 */
function Navigator({
  id,
  catalog,
  page,
  shown,
  goTo,
  slider,
}: SliderProps & { id: string; shown: number; slider: ReactNode }) {
  const t = useTranslations("Reader");
  const previous = surahStep(catalog.surahs, page, false);
  const next = surahStep(catalog.surahs, page, true);
  // A name for the buttons at the ends, which have no surah to name: the label without its blank placeholder.
  const bare = (key: "previousSurah" | "nextSurah") => t(key, { surah: "" }).replace(/[:\s]+$/, "");
  return (
    <fieldset id={id} className="surah-navigator" aria-label={t("surahPicker")}>
      <div className="navigator-row">
        <button
          type="button"
          className="navigator-step"
          disabled={!previous}
          aria-label={
            previous ? t("previousSurah", { surah: previous.name }) : bare("previousSurah")
          }
          onClick={() => previous && goTo(previous.page)}
        >
          {/* Back, towards the start of the line: the right. */}
          <ChevronLeft aria-hidden="true" className="rtl:rotate-180" />
          <span>{previous?.name}</span>
        </button>
        <div className="navigator-place">
          <PagePlace catalog={catalog} page={shown} />
        </div>
        <button
          type="button"
          className="navigator-step"
          disabled={!next}
          aria-label={next ? t("nextSurah", { surah: next.name }) : bare("nextSurah")}
          onClick={() => next && goTo(next.page)}
        >
          <span>{next?.name}</span>
          <ChevronRight aria-hidden="true" className="rtl:rotate-180" />
        </button>
      </div>
      {slider}
    </fieldset>
  );
}

/**
 * Dims the page while [trigger] has something open in [within]. A tap beside that closes it, rather than reaching the
 * page, and gives the focus back to [trigger]. The scrim keeps the pointer from what it dims, not the keyboard: Escape
 * does as the tap, and it closes too once the focus lands outside [within].
 */
function Scrim({
  within,
  trigger,
  close,
}: {
  within: RefObject<HTMLElement | null>;
  trigger: RefObject<HTMLButtonElement | null>;
  close: () => void;
}) {
  const goBack = () => {
    trigger.current?.focus();
    close();
  };
  const onKey = useEffectEvent((e: KeyboardEvent) => {
    if (e.key !== "Escape" || e.defaultPrevented) return;
    // Before the reader's own Escape (reader.tsx), which skips a key taken already.
    e.preventDefault();
    goBack();
  });
  // Where the focus lands decides, not where it leaves from: a focus lost to nothing (a button that went disabled
  // under it) closes nothing, but where it goes from there does, if that is outside.
  const onFocus = useEffectEvent((e: FocusEvent) => {
    if (e.target instanceof Node && !within.current?.contains(e.target)) close();
  });
  useEffect(() => {
    document.addEventListener("keydown", onKey);
    document.addEventListener("focusin", onFocus);
    return () => {
      document.removeEventListener("keydown", onKey);
      document.removeEventListener("focusin", onFocus);
    };
  }, []);
  return <div className="toolbar-scrim" aria-hidden="true" onClick={goBack} />;
}

/**
 * «الأدوات» of the toolbar and of a low rail: [tools] as labelled buttons stacked above the toolbar or beside the rail,
 * which pop in from the bottom one.
 */
function ToolsButton({
  id,
  tools,
  open,
  onToggle,
  onChoose,
  trigger,
}: {
  id: string;
  tools: Tool[];
  open: boolean;
  onToggle: () => void;
  onChoose: () => void;
  trigger: Ref<HTMLButtonElement>;
}) {
  const t = useTranslations("Reader");
  return (
    <span className="tools-anchor">
      <Tip label={t("tools")}>
        <button
          ref={trigger}
          type="button"
          className="icon-btn plain tools-btn"
          aria-label={t("tools")}
          aria-expanded={open}
          aria-controls={open ? id : undefined}
          onClick={onToggle}
        >
          {/* Keyed, so that the icon that comes turns in. */}
          {open ? (
            <X key="close" aria-hidden="true" className="turns-in" />
          ) : (
            <Ellipsis key="open" aria-hidden="true" className="turns-in" />
          )}
        </button>
      </Tip>
      {open && (
        <fieldset id={id} className="tools-menu" aria-label={t("tools")}>
          {tools.map(({ key, icon: Icon, label, onClick, disabled }, i) => (
            <button
              key={key}
              type="button"
              className="tool-pill"
              disabled={disabled}
              // The lowest pops first, nearest the button.
              style={{ "--order": tools.length - 1 - i } as CSSProperties}
              onClick={() => {
                onChoose();
                onClick();
              }}
            >
              <Icon aria-hidden="true" />
              {label}
            </button>
          ))}
        </fieldset>
      )}
    </span>
  );
}

/**
 * The foot of a compact window: the toolbar, with the page and its first surah at the right ([Navigator]) and
 * «الأدوات» at the left ([ToolsButton]), and «استماع» beside it at the left, filled and as tall as the toolbar.
 * While the recitation is docked ([docked]) «استماع» shrinks away and the toolbar takes its width: the dock's play
 * button stands for it.
 *
 * What opens above the toolbar closes with Escape, a tap beside it (on the scrim that dims the page meanwhile), or
 * when the bars hide, and gives the focus back to the button that opened it. It follows its button in the order of
 * the page, so that Tab reaches it next.
 */
export function BottomToolbar({
  visible,
  actions,
  docked,
  ...slider
}: SliderProps & { visible: boolean; actions: ReaderActions; docked: boolean }) {
  const t = useTranslations("Reader");
  const tools = useTools(actions);
  const [opened, setOpened] = useState<Opened>();
  const chip = useRef<HTMLButtonElement>(null);
  const toolsButton = useRef<HTMLButtonElement>(null);
  const row = useRef<HTMLDivElement>(null);
  const ids = useId();
  // «استماع» shrinks away or grows back, and the buttons beside it slide under a pointer that stays where it pressed:
  // their tooltips, which open at once while the one of «استماع» has just been open, wait for the pointer to move.
  // The focus that moves with «استماع» (morphListen) opens none either.
  const hush = useRef({ still: false, until: 0 });
  const wasDocked = useRef(docked);
  useLayoutEffect(() => {
    if (wasDocked.current === docked) return;
    wasDocked.current = docked;
    hush.current = { still: true, until: performance.now() + 1000 };
    const moved = (e: PointerEvent) => {
      if (!e.movementX && !e.movementY) return;
      hush.current.still = false;
      document.removeEventListener("pointermove", moved);
    };
    document.addEventListener("pointermove", moved);
    return () => document.removeEventListener("pointermove", moved);
  }, [docked]);
  const hushed = (reason: string) =>
    reason === "trigger-hover" ? hush.current.still : performance.now() < hush.current.until;
  // The bars hid under it: nothing is left to return the focus to.
  if (!visible && opened) setOpened(undefined);
  const close = () => setOpened(undefined);
  const toggle = (which: Opened) => setOpened((current) => (current === which ? undefined : which));
  return (
    <>
      {opened && (
        <Scrim within={row} trigger={opened === "navigator" ? chip : toolsButton} close={close} />
      )}
      <div className="reader-foot" inert={!visible}>
        <HushTips value={hushed}>
          <PageSlider {...slider}>
            {(input, _card, shown) => {
              const first = surahsOn(slider.catalog, shown)[0];
              const navigator = opened === "navigator";
              return (
                <div ref={row} className="toolbar-row">
                  <div className="reader-toolbar">
                    <TipSide value="top">
                      <Tip label={t("surahPicker")} describes>
                        <button
                          ref={chip}
                          type="button"
                          className="surah-chip"
                          // Named by what it shows, as on Android and iOS; its tooltip says what it does.
                          aria-label={t("pageSurah", {
                            page: formatNumber(shown),
                            surah: first?.name ?? "",
                          })}
                          aria-expanded={navigator}
                          aria-controls={navigator ? `${ids}-navigator` : undefined}
                          onClick={() => toggle("navigator")}
                        >
                          <span className="surah-chip-page">{formatNumber(shown)}</span>
                          <span className="surah-chip-dot">·</span>
                          <span className="truncate">{first?.name}</span>
                          {navigator ? (
                            <ChevronsDownUp key="open" aria-hidden="true" className="turns-in" />
                          ) : (
                            <ChevronsUpDown key="closed" aria-hidden="true" className="turns-in" />
                          )}
                        </button>
                      </Tip>
                    </TipSide>
                    {navigator && (
                      <Navigator {...slider} id={`${ids}-navigator`} shown={shown} slider={input} />
                    )}
                    <span className="flex-1" />
                    {actions.wirdChip?.(false)}
                    <TipSide value="top">
                      <ToolsButton
                        id={`${ids}-tools`}
                        tools={tools}
                        open={opened === "tools"}
                        trigger={toolsButton}
                        onToggle={() => toggle("tools")}
                        onChoose={close}
                      />
                    </TipSide>
                  </div>
                  <Tip label={t("recite")}>
                    <button
                      type="button"
                      className="listen-fab"
                      data-running={actions.running ? "" : undefined}
                      data-gone={docked ? "" : undefined}
                      inert={docked}
                      aria-label={t("recite")}
                      onClick={() => {
                        // The dock comes up where the open card or menu is.
                        close();
                        actions.listen();
                      }}
                    >
                      <Play aria-hidden="true" fill="currentColor" />
                    </button>
                  </Tip>
                </div>
              );
            }}
          </PageSlider>
        </HushTips>
      </div>
    </>
  );
}

/**
 * The rails of a wide or a short window, in small groups by what they are for (native `ReaderRails.kt`). At the right:
 * «الفهرس» in the corner, where the top bar has it, over «البحث» and «الإعدادات», which leave the page; below, the mode
 * alone (the [ModeButton] of a rail, and what follows it), the one coloured button of its side. At the left: «ص ١» over
 * a vertical slider, page 1 at the top, its card beside the rail; below, the tools of the toolbar and «استماع» filled.
 * A [low] window has no room for a button each and a slider a finger can aim along: they wait behind «الأدوات».
 */
function Rails({
  visible,
  low,
  actions,
  mode,
  ...slider
}: SliderProps & { visible: boolean; low: boolean; actions: ReaderActions; mode: ReactNode }) {
  const t = useTranslations("Reader");
  const tools = useTools(actions);
  const id = useId();
  const [opened, setOpened] = useState(false);
  const rail = useRef<HTMLDivElement>(null);
  const trigger = useRef<HTMLButtonElement>(null);
  const close = () => setOpened(false);
  // The rails hid under it, or the window grew and shows each tool.
  if (opened && !(visible && low)) close();
  return (
    <>
      <div className="reader-side start" inert={!visible}>
        <TipSide value="inline-end">
          <div className="reader-rail">
            <ChromeButton icon={IndexIcon} label={t("index")} onClick={actions.index} tint />
            <ChromeButton icon={Search} label={t("search")} onClick={actions.search} tint />
            <ChromeButton icon={Settings} label={t("settings")} onClick={actions.settings} tint />
          </div>
          <div className="reader-rail">{mode}</div>
        </TipSide>
      </div>
      {opened && <Scrim within={rail} trigger={trigger} close={close} />}
      <TipSide value="inline-start">
        <PageSlider {...slider} vertical>
          {(input, card, shown) => (
            <div className="reader-side end" inert={!visible}>
              <div className="reader-rail pages">
                {card}
                <PageNumber page={shown} />
                {input}
              </div>
              <div ref={rail} className="reader-rail">
                {actions.zoom && (
                  <ChromeButton
                    icon={actions.zoom.zoomed ? ZoomOut : ZoomIn}
                    label={t(actions.zoom.zoomed ? "zoomOut" : "zoomIn")}
                    onClick={actions.zoom.toggle}
                  />
                )}
                {low ? (
                  <ToolsButton
                    id={id}
                    tools={tools}
                    open={opened}
                    trigger={trigger}
                    onToggle={() => setOpened((open) => !open)}
                    onChoose={close}
                  />
                ) : (
                  tools.map(({ key, ...tool }) =>
                    // The chip stands for «وردي» where there is one: it opens it too.
                    key === "wird" && actions.wirdChip ? (
                      <span key={key} className="contents">
                        {actions.wirdChip(true, <ChromeButton {...tool} />)}
                      </span>
                    ) : (
                      <ChromeButton key={key} {...tool} />
                    ),
                  )
                )}
                <Tip label={t("recite")}>
                  <button
                    type="button"
                    className="main-btn"
                    data-running={actions.running ? "" : undefined}
                    aria-label={t("recite")}
                    onClick={() => {
                      close();
                      actions.listen();
                    }}
                  >
                    {/* Filled, as the play buttons of the recitation are. */}
                    <Play aria-hidden="true" fill="currentColor" />
                  </button>
                </Tip>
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
function PageArrows({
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
 * The arrows with the rails, or with the top bar of a compact window, whose foot is [BottomToolbar]. The reader draws
 * the page before this file and the library of its menus and tooltips have loaded (split.ts), and the row of what
 * runs over it between the two, which stays as it is when they come.
 */
export function Bars({
  rails,
  low,
  visible,
  previous,
  next,
  arrows,
  actions,
  mode,
  ...slider
}: SliderProps & {
  /** The controls stand as rails ([useWindowShape]). */
  rails: boolean;
  /** Too low for every tool in the rails ([useWindowShape]). */
  low: boolean;
  visible: boolean;
  /** The pages the arrows turn to, where they show. */
  previous: number;
  next: number;
  arrows: boolean;
  actions: ReaderActions;
  mode: Omit<ComponentProps<typeof ModeButton>, "rail">;
}) {
  return (
    <>
      {arrows && (
        <PageArrows previous={previous} next={next} visible={visible} goTo={slider.goTo} />
      )}
      {rails ? (
        <Rails
          {...slider}
          visible={visible}
          low={low}
          actions={actions}
          mode={<ModeButton {...mode} rail />}
        />
      ) : (
        <TopBar visible={visible} actions={actions} mode={<ModeButton {...mode} />} />
      )}
    </>
  );
}
