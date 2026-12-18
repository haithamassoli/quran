import { ArrowLeft, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, type Ref, useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";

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

// The time the leaving sheet needs in reader.css.
const LEAVE_MS = 180;

// A native dialog keeps focus inside the top sheet, including nested note and bookmark editors.
export function Sheet({
  title,
  onClose,
  children,
  actions,
  side,
  size,
  stays,
  back,
  hideTitle,
  bodyRef,
}: SheetProps) {
  const t = useTranslations("Reader");
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    // A dialog gives the focus back when it closes, but React removes this one before closing it: the button that
    // opened it (a word or an ayah number of the page) gets it back here, unless something else has taken it.
    const opener = document.activeElement;
    dialog?.showModal();
    return () => {
      dialog?.close();
      const now = document.activeElement;
      if (opener instanceof HTMLElement && opener.isConnected && (!now || now === document.body))
        opener.focus({ preventScroll: true });
    };
  }, []);
  const [leaving, setLeaving] = useState(false);
  const timer = useRef(0);
  useEffect(() => () => clearTimeout(timer.current), []);
  function leave() {
    if (leaving) return;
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
      className={`reader-sheet ${side ? "drawer" : (size ?? "")}`}
      aria-label={title}
      data-leaving={leaving ? "" : undefined}
      onKeyDown={(e) => {
        // Cancelling the key keeps the dialog from turning it into a cancel, which would close the whole sheet. A
        // sheet opened inside this one (a note's editor) gets its own Escape: React bubbles it here through the portal.
        if (e.key !== "Escape" || !back || !e.currentTarget.contains(e.target as Node)) return;
        e.preventDefault();
        e.stopPropagation();
        back.onBack();
      }}
      onCancel={(e) => {
        e.stopPropagation();
        e.preventDefault();
        leave();
      }}
      closedby="any"
      onClose={(e) => {
        if (!e.currentTarget.open && e.currentTarget.isConnected) onClose();
      }}
    >
      <div className="flex items-center gap-2 px-3 py-2 border-b">
        {back && (
          <button
            ref={back.ref}
            // 48px, the touch target of the native back button: the way back is pressed often, at the sheet's corner.
            className="icon-btn size-12 min-h-12"
            aria-label={back.label}
            title={back.label}
            type="button"
            onClick={back.onBack}
          >
            <ArrowLeft className="rtl:rotate-180" aria-hidden="true" />
          </button>
        )}
        {/* Hidden, the heading takes no other class: its padding would outweigh sr-only's and show a sliver of it. */}
        <h2
          className={
            hideTitle
              ? "sr-only"
              : `min-w-0 flex-1 truncate font-semibold text-lg ${back ? "" : "ps-2"}`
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
      <div
        ref={bodyRef}
        className="flex flex-col min-h-0 flex-1 overflow-y-auto overscroll-contain"
      >
        {children}
      </div>
      {/* Where a notice is read out while this sheet is on top: a modal dialog hides the rest from assistive tech. */}
      <p role="status" className="sr-only" data-notice="" />
    </dialog>,
    document.body,
  );
}
