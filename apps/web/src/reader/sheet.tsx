import { ArrowLeft, X } from "lucide-react";
import {
  type CSSProperties,
  createContext,
  type ReactNode,
  type Ref,
  useContext,
  useEffect,
  useEffectEvent,
  useRef,
  useState,
} from "react";
import { createPortal } from "react-dom";
import { useFirstTranslations } from "@/i18n/use-first";
import { sheetsChanged } from "./notice";
import { forget } from "./opening";
import { pointerDown } from "./pointers";
import { spreadQuery, useMedia } from "./window-shape";

interface SheetProps {
  title: string;
  onClose: () => void;
  actions?: ReactNode;
  children: ReactNode;
  side?: boolean;
  /**
   * `wide`: up to 56rem, for a sheet with a preview beside its choices (sharing an ayah). `full`: the whole window
   * on a phone and most of it elsewhere, for a screen of its own over the reader (the surah list, the reciters).
   */
  size?: "wide" | "full";
  /**
   * On a window wide enough for two pages (reader.css), the edge the sheet stands at, full height, so that the page
   * it is about stays in sight: the one away from the pressed ayah. Elsewhere it is an ordinary sheet. A sheet opened
   * inside it (the editor of a note) takes its place, unless it has a [size] of its own.
   */
  beside?: Beside;
  /**
   * For a sheet the page opened: which press did, a new object for each. The sheet that is open already then shows the
   * content of the next press in its place: from its beginning, at the edge [beside] asks for by now, and with the focus,
   * so that a screen reader names it.
   */
  press?: object;
  /**
   * [beside] the page it leaves the page in use, on the windows where it stands there: not modal, and nothing dims.
   * Elsewhere it is modal as every sheet, and it goes from one to the other as the window turns.
   */
  free?: boolean;
  /** `onClose` only steps back inside the sheet, which then has nothing to fade out for. */
  stays?: boolean;
  /**
   * A way back, before the title: the word panel's ayah actions return to the panel, the share page to what it was
   * opened from. Escape takes it too, as the phones' system back does; the close button still closes the sheet.
   */
  back?: { label: string; onBack: () => void; ref?: Ref<HTMLButtonElement> };
  /**
   * The title is shown by the content already: the heading is left to screen readers, and the dialog keeps it as its
   * name. The word panel's ayah reference, in its bar under the segments.
   */
  hideTitle?: boolean;
  /** The scrolling body, whose position a sheet that changes its content keeps for the way back. */
  bodyRef?: Ref<HTMLDivElement>;
}

/** The edge of the window a sheet stands at beside the page. */
export type Beside = "left" | "right";
const SheetBeside = createContext<Beside | undefined>(undefined);
/** Whether the reader behind the sheets shows two facing pages, which decides where a page stands in the window. */
export const TwoPages = createContext(false);

// The time the leaving sheet needs in reader.css.
const LEAVE_MS = 180;

/**
 * The open sheets, the top one last. The browser sends Escape to the focused element, and once that element is
 * gone (a share stepper disabled at its end, «فاصل آخر…» replaced by the full list) the focus is on the body,
 * outside every sheet: only this order then says which sheet the key belongs to.
 */
const sheets: HTMLDialogElement[] = [];

/** A free sheet has gone in this very commit: the one that comes in its place is there at once, without sliding in. */
let replaced = false;

/**
 * Shows [dialog], modal or not, in place of how it is shown now. The sheets opened inside it are shown again over it: a
 * modal dialog goes on top of those that were there. What had the focus keeps it, and the text its place.
 */
function present(dialog: HTMLDialogElement, modal: boolean) {
  const again = dialog.open;
  const focused = document.activeElement;
  const above = modal && again ? sheets.slice(sheets.indexOf(dialog) + 1) : [];
  for (const sheet of [dialog, ...above]) {
    const places = [...sheet.querySelectorAll<HTMLElement>(".overflow-y-auto")].map(
      (scroller) => [scroller, scroller.scrollTop] as const,
    );
    if (sheet.open) sheet.close();
    if (modal) sheet.showModal();
    else sheet.show();
    for (const [scroller, top] of places) scroller.scrollTop = top;
  }
  if (again && focused instanceof HTMLElement) focused.focus({ preventScroll: true });
}

/**
 * A look for every sheet opened inside it, the ones those sheets open included: a class and custom properties on the
 * dialog. The sheet is portalled to the body, out of reach of the CSS of the screen that opened it. The listening
 * screen gives its sheets the surah's colours this way (listening.css), and the same sheet opened from the reader
 * keeps the app's theme.
 */
export const SheetLook = createContext<{ className: string; style?: CSSProperties } | undefined>(
  undefined,
);

// A native modal dialog keeps focus inside the top sheet, including nested note and bookmark editors.
export function Sheet({
  title,
  onClose,
  children,
  actions,
  side,
  size,
  beside,
  press,
  free: leavesPage,
  stays,
  back,
  hideTitle,
  bodyRef,
}: SheetProps) {
  const t = useFirstTranslations("Reader");
  const look = useContext(SheetLook);
  const outer = useContext(SheetBeside);
  // The edge it opened at: the word panel goes from word to word, onto the other page too, and must not jump across.
  // It is chosen again when the window turns between one page and two, which puts the page somewhere else, and when the
  // page is pressed again: the sheet must not stand over what was pressed.
  const spread = useContext(TwoPages);
  const wanted = beside ?? (side || size ? undefined : outer);
  const [stand, setStand] = useState({ edge: wanted, spread, press });
  const [leaving, setLeaving] = useState(false);
  if (stand.spread !== spread || stand.press !== press) {
    setStand({ edge: wanted, spread, press });
    // Pressed again while it leaves: it stays.
    if (stand.press !== press) setLeaving(false);
  }
  const { edge } = stand;
  const wide = useMedia(spreadQuery);
  const free = wide && edge !== undefined && leavesPage === true;
  const ref = useRef<HTMLDialogElement>(null);
  const opener = useRef<Element>(null);
  const timer = useRef(0);
  // The last press was outside a free sheet: the focus that it took away is not the sheet's to bring back.
  const outside = useRef(false);
  const [held, setHeld] = useState(pointerDown);
  useEffect(() => {
    if (!held) return;
    // Not from its release on: Chrome takes a finger lifted soon after the sheet opened for a tap as well, and sends the
    // click of that a frame or more later, over the backdrop by then. It comes without a press of its own.
    const press = (e: PointerEvent) => {
      if (e.isPrimary) setHeld(false);
    };
    window.addEventListener("pointerdown", press, { capture: true });
    return () => window.removeEventListener("pointerdown", press, { capture: true });
  }, [held]);
  const show = useEffectEvent((dialog: HTMLDialogElement) => {
    if (free && replaced) dialog.dataset.instead = "";
    present(dialog, !free);
    // Not on its first button, which may move a bookmark: Enter opened it, and is perhaps still down.
    if (leavesPage !== undefined) dialog.focus({ preventScroll: true });
  });
  const gone = useEffectEvent(() => {
    replaced = free && !leaving;
    // The effects of the sheet that comes instead run right after this.
    setTimeout(() => {
      replaced = false;
    });
  });
  useEffect(() => {
    const dialog = ref.current;
    // A dialog gives the focus back when it closes, but React removes this one before closing it: the button that
    // opened it (a word or an ayah number of the page) gets it back here, unless something else has taken it.
    opener.current = document.activeElement;
    if (dialog) {
      show(dialog);
      sheets.push(dialog);
    }
    // What was asked for before must not open in its place: a note may be half written by then.
    forget();
    window.dispatchEvent(new Event(sheetsChanged));
    return () => {
      gone();
      if (dialog && sheets.includes(dialog)) sheets.splice(sheets.indexOf(dialog), 1);
      dialog?.close();
      window.dispatchEvent(new Event(sheetsChanged));
      const now = document.activeElement;
      const from = opener.current;
      if (from instanceof HTMLElement && from.isConnected && (!now || now === document.body))
        from.focus({ preventScroll: true });
    };
  }, []);
  // The window turned.
  useEffect(() => {
    const dialog = ref.current;
    if (!dialog?.open || dialog.matches(":modal") === !free) return;
    present(dialog, !free);
    window.dispatchEvent(new Event(sheetsChanged));
  }, [free]);
  const pressed = useRef(press);
  useEffect(() => {
    const dialog = ref.current;
    if (!dialog || pressed.current === press) return;
    pressed.current = press;
    clearTimeout(timer.current);
    const now = document.activeElement;
    if (now && now !== document.body && !dialog.contains(now)) opener.current = now;
    dialog.focus({ preventScroll: true });
    for (const scroller of dialog.querySelectorAll(".overflow-y-auto")) scroller.scrollTop = 0;
  }, [press]);
  // A press on the page takes the focus out of a free sheet, also where nothing there takes it: the keys are the page's
  // from then on.
  useEffect(() => {
    if (!free) return;
    const leave = (e: PointerEvent) => {
      const dialog = ref.current;
      if (!dialog || sheets.at(-1) !== dialog) return;
      outside.current = !dialog.contains(e.target as Node);
      const focused = document.activeElement;
      if (outside.current && dialog.contains(focused)) (focused as HTMLElement).blur();
    };
    window.addEventListener("pointerdown", leave, { capture: true });
    return () => {
      outside.current = false;
      window.removeEventListener("pointerdown", leave, { capture: true });
    };
  }, [free]);
  const step = back?.onBack ?? (stays ? onClose : undefined);
  /** What was asked for before the step back must not open over what it leads to. */
  function stepBack() {
    forget();
    step?.();
  }
  // Escape takes the way back of the top sheet, or the step of one that stays, wherever the focus is. Cancelling the
  // key keeps the dialog from turning it into a cancel: Chrome lets a page cancel that only once per user activation,
  // and Escape is not one, so a second Escape in a row would close the whole sheet. A sheet opened inside this one (a
  // note's editor) is on top and takes its own Escape. Listening on the window lets a field that empties itself on
  // Escape go first. A free sheet closes with it too, which a browser does by itself only for a modal one, but a menu
  // opened from the bars beside it goes before it. So does the upper one of two: sheets shown again as the window turned
  // are one group to Chrome, which would close them all at once.
  const onEscape = useEffectEvent((e: KeyboardEvent) => {
    if (e.key !== "Escape" || e.defaultPrevented || sheets.at(-1) !== ref.current) return;
    if (e.isComposing) return;
    if (!step && ((!free && sheets.length < 2) || document.querySelector('[role="menu"]'))) return;
    e.preventDefault();
    if (step) stepBack();
    else leave();
  });
  useEffect(() => {
    window.addEventListener("keydown", onEscape);
    return () => window.removeEventListener("keydown", onEscape);
  }, []);
  // A control that is disabled or removed under the focus (a share stepper at its end, «التالي» while the next word
  // loads) drops it on the body, outside every sheet, where Tab starts over and a screen reader loses its place.
  // The sheet takes it instead; a control that knows a better place (the stepper's other step) has moved it already.
  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    let timer = 0;
    function keep(e: FocusEvent) {
      if (e.relatedTarget || outside.current) return;
      clearTimeout(timer);
      timer = window.setTimeout(() => {
        const lost = !document.activeElement || document.activeElement === document.body;
        if (lost && dialog?.open && sheets.at(-1) === dialog) dialog.focus({ preventScroll: true });
      });
    }
    const back = () => {
      outside.current = false;
    };
    dialog.addEventListener("focusout", keep);
    dialog.addEventListener("focusin", back);
    return () => {
      clearTimeout(timer);
      dialog.removeEventListener("focusout", keep);
      dialog.removeEventListener("focusin", back);
    };
  }, []);
  // A press on the backdrop closes the whole sheet; any other close request (a phone's system back) steps back when
  // there is a way back, as Escape does.
  const pressedBackdrop = useRef(false);
  useEffect(() => () => clearTimeout(timer.current), []);
  function leave() {
    if (leaving) return;
    forget();
    if (stays) {
      onClose();
      return;
    }
    setLeaving(true);
    timer.current = window.setTimeout(() => {
      setLeaving(false);
      onClose();
    }, LEAVE_MS);
  }
  return createPortal(
    <dialog
      ref={ref}
      className={`reader-sheet ${side ? "drawer" : (size ?? "")} ${look?.className ?? ""}`}
      data-beside={edge}
      data-free={free ? "" : undefined}
      style={look?.style}
      aria-label={title}
      // Focusable from script only, for the focus that its controls drop.
      tabIndex={-1}
      data-leaving={leaving ? "" : undefined}
      onPointerDown={(e) => {
        pressedBackdrop.current = !free && e.target === e.currentTarget;
      }}
      onKeyDown={() => {
        pressedBackdrop.current = false;
      }}
      onCancel={(e) => {
        e.stopPropagation();
        e.preventDefault();
        const light = pressedBackdrop.current;
        pressedBackdrop.current = false;
        if (back && !light) stepBack();
        else leave();
      }}
      closedby={held || free ? "closerequest" : "any"}
      onClose={(e) => {
        const dialog = e.currentTarget;
        if (dialog.open || !dialog.isConnected) return;
        // Closed unasked, as Chrome does on a second system back without a press in between: a sheet that only steps
        // back is still wanted.
        if (stays) dialog.showModal();
        onClose();
      }}
    >
      <div className="sheet-head flex items-center gap-2 px-3 py-2 border-b">
        {back && (
          <button
            ref={back.ref}
            // 48px, the touch target of the native back button: the way back is pressed often, at the sheet's corner.
            // Its width gives way to very large text as that of the other buttons does (reader.css).
            className="icon-btn min-h-12 w-[min(3rem,15vw)]"
            aria-label={back.label}
            title={back.label}
            type="button"
            onClick={stepBack}
          >
            <ArrowLeft className="rtl:rotate-180" aria-hidden="true" />
          </button>
        )}
        {/* Very large text gives way to the buttons beside it, or the number of the ayah would be cut off its reference.
            Hidden, the heading takes no other class: its padding would outweigh sr-only's and show a sliver of it. */}
        <h2
          className={
            hideTitle
              ? "sr-only"
              : `min-w-0 flex-1 truncate font-semibold text-[min(1.125rem,5.5vw)] leading-7 ${back ? "" : "ps-2"}`
          }
        >
          {title}
        </h2>
        {/* Holds the place of the hidden title, so the buttons stay at the end. */}
        {hideTitle && <div className="flex-1" />}
        {actions}
        <button className="icon-btn" aria-label={t("close")} type="button" onClick={leave}>
          <X />
        </button>
      </div>
      {/* Positioned, so that a hidden radio of a row (sr-only is absolute) scrolls with it. Otherwise it stays far down
          the dialog, and the focus scrolls the dialog itself there: a sheet with nothing in it. */}
      <div
        ref={bodyRef}
        className="relative flex flex-col min-h-0 flex-1 overflow-y-auto overscroll-contain"
      >
        <SheetBeside value={edge}>{children}</SheetBeside>
      </div>
      {/* Where a notice is read out while this sheet is on top: a modal dialog hides the rest from assistive tech. */}
      <p role="status" className="sr-only" data-notice="" />
    </dialog>,
    document.body,
  );
}
