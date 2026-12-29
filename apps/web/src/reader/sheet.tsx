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

/**
 * A look for every sheet opened inside it, the ones those sheets open included: a class and custom properties on the
 * dialog. The sheet is portalled to the body, out of reach of the CSS of the screen that opened it. The listening
 * screen gives its sheets the surah's colours this way (listening.css), and the same sheet opened from the reader
 * keeps the app's theme.
 */
export const SheetLook = createContext<{ className: string; style?: CSSProperties } | undefined>(
  undefined,
);

// A native dialog keeps focus inside the top sheet, including nested note and bookmark editors.
export function Sheet({
  title,
  onClose,
  children,
  actions,
  side,
  size,
  beside,
  stays,
  back,
  hideTitle,
  bodyRef,
}: SheetProps) {
  const t = useFirstTranslations("Reader");
  const look = useContext(SheetLook);
  const outer = useContext(SheetBeside);
  // The edge it opened at: the word panel goes from word to word, onto the other page too, and must not jump across.
  // Only when the window turns between one page and two is the page somewhere else, and the edge chosen again.
  const spread = useContext(TwoPages);
  const wanted = beside ?? (side || size ? undefined : outer);
  const [stand, setStand] = useState({ edge: wanted, spread });
  if (stand.spread !== spread) setStand({ edge: wanted, spread });
  const { edge } = stand;
  const ref = useRef<HTMLDialogElement>(null);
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
  useEffect(() => {
    const dialog = ref.current;
    // A dialog gives the focus back when it closes, but React removes this one before closing it: the button that
    // opened it (a word or an ayah number of the page) gets it back here, unless something else has taken it.
    const opener = document.activeElement;
    dialog?.showModal();
    if (dialog) sheets.push(dialog);
    // What was asked for before must not open in its place: a note may be half written by then.
    forget();
    window.dispatchEvent(new Event(sheetsChanged));
    return () => {
      if (dialog && sheets.includes(dialog)) sheets.splice(sheets.indexOf(dialog), 1);
      dialog?.close();
      window.dispatchEvent(new Event(sheetsChanged));
      const now = document.activeElement;
      if (opener instanceof HTMLElement && opener.isConnected && (!now || now === document.body))
        opener.focus({ preventScroll: true });
    };
  }, []);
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
  // Escape go first.
  const onEscape = useEffectEvent((e: KeyboardEvent) => {
    if (e.key !== "Escape" || e.defaultPrevented || !step || sheets.at(-1) !== ref.current) return;
    e.preventDefault();
    stepBack();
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
      if (e.relatedTarget) return;
      clearTimeout(timer);
      timer = window.setTimeout(() => {
        const lost = !document.activeElement || document.activeElement === document.body;
        if (lost && dialog?.open && sheets.at(-1) === dialog) dialog.focus({ preventScroll: true });
      });
    }
    dialog.addEventListener("focusout", keep);
    return () => {
      clearTimeout(timer);
      dialog.removeEventListener("focusout", keep);
    };
  }, []);
  // A press on the backdrop closes the whole sheet; any other close request (a phone's system back) steps back when
  // there is a way back, as Escape does.
  const pressedBackdrop = useRef(false);
  const [leaving, setLeaving] = useState(false);
  const timer = useRef(0);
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
      style={look?.style}
      aria-label={title}
      // Focusable from script only, for the focus that its controls drop.
      tabIndex={-1}
      data-leaving={leaving ? "" : undefined}
      onPointerDown={(e) => {
        pressedBackdrop.current = e.target === e.currentTarget;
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
      closedby={held ? "closerequest" : "any"}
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
