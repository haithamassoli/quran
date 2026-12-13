import { X } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useRef } from "react";
import { createPortal } from "react-dom";

interface SheetProps {
  title: string;
  onClose: () => void;
  actions?: ReactNode;
  children: ReactNode;
  side?: boolean;
}

// A native dialog keeps focus inside the top sheet, including nested note and bookmark editors.
export function Sheet({ title, onClose, children, actions, side }: SheetProps) {
  const t = useTranslations("Reader");
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);
  return createPortal(
    <dialog
      ref={ref}
      className={`reader-sheet ${side ? "drawer" : ""}`}
      aria-label={title}
      onCancel={(e) => {
        e.stopPropagation();
        e.preventDefault();
        onClose();
      }}
      closedby="any"
      onClose={(e) => {
        if (!e.currentTarget.open && e.currentTarget.isConnected) onClose();
      }}
    >
      <div className="flex items-center gap-2 px-3 py-2 border-b">
        <h2 className="min-w-0 flex-1 truncate ps-2 font-semibold text-lg">{title}</h2>
        {actions}
        <button className="icon-btn" aria-label={t("close")} type="button" onClick={onClose}>
          <X />
        </button>
      </div>
      <div className="flex flex-col min-h-0 flex-1 overflow-y-auto overscroll-contain">
        {children}
      </div>
    </dialog>,
    document.body,
  );
}
