import { X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useRef, useState } from "react";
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
}

// The time the leaving sheet needs in reader.css.
const LEAVE_MS = 180;

// A native dialog keeps focus inside the top sheet, including nested note and bookmark editors.
export function Sheet({ title, onClose, children, actions, side, size, stays }: SheetProps) {
  const t = useTranslations("Reader");
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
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
        <h2 className="min-w-0 flex-1 truncate ps-2 font-semibold text-lg">{title}</h2>
        {actions}
        <button className="icon-btn" aria-label={t("close")} type="button" onClick={leave}>
          <X />
        </button>
      </div>
      <div className="flex flex-col min-h-0 flex-1 overflow-y-auto overscroll-contain">
        {children}
      </div>
      {/* Where a notice is read out while this sheet is on top: a modal dialog hides the rest from assistive tech. */}
      <p role="status" className="sr-only" data-notice="" />
    </dialog>,
    document.body,
  );
}
