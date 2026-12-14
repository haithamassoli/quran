import { X } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { readData } from "../data";
import { Sheet } from "../sheet";
import type { Catalog, GoTo } from "../types";
import type { Choice } from "./gestures";
import { type Color, dot, Swatches, usePracticeSettings } from "./settings";

export function MarkPopover({
  choice,
  onClose,
  page,
}: {
  choice: Choice;
  onClose: () => void;
  page: number;
}) {
  const t = useTranslations("Practice");
  const { mark, marks } = usePracticeSettings();
  const { key, box } = choice;
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current;
    dialog?.showModal();
    return () => dialog?.close();
  }, []);
  function select(color?: Color) {
    mark(key, page, color);
    onClose();
  }
  return (
    <dialog
      ref={ref}
      onCancel={onClose}
      onPointerDown={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
      className="settles fixed m-0 rounded-full bg-popover text-popover-foreground shadow-lg ring-1 ring-border backdrop:bg-transparent"
      style={{
        insetInlineStart: `clamp(8px, calc(100vw - ${box.x + box.width / 2}px - 115px), 100vw - 238px)`,
        top: box.top > 72 ? box.top - 64 : box.bottom + 6,
      }}
      aria-label={t("color")}
    >
      <div className="flex items-center p-1">
        <Swatches chosen={marks[key]?.color} choose={select} />
        {marks[key] && (
          <button
            type="button"
            className="icon-btn"
            aria-label={t("unmark")}
            onClick={() => select()}
          >
            <X />
          </button>
        )}
      </div>
    </dialog>
  );
}

export function Marks({
  catalog,
  onClose,
  goTo,
  review,
}: {
  catalog: Catalog;
  onClose: () => void;
  goTo: GoTo;
  review: () => void;
}) {
  const t = useTranslations("Practice");
  const training = useTranslations("Training");
  const { marks, mark } = usePracticeSettings();
  const [names, setNames] = useState<Record<number, string>>({});
  // Persist only the location and colour. A failed lookup can still show the word number.
  const [keys] = useState(() => Object.keys(marks));
  useEffect(() => {
    const abort = new AbortController();
    async function load() {
      for (let i = 0; i < keys.length; i += 64) {
        const words = await readData<Record<number, string>>(
          `words/${keys.slice(i, i + 64).join(",")}`,
          abort.signal,
        );
        setNames((prior) => ({ ...prior, ...words }));
      }
    }
    void load().catch(() => {});
    return () => abort.abort();
  }, [keys]);

  const rows = Object.keys(marks).map(Number);
  return (
    <Sheet title={t("marks")} onClose={onClose}>
      <button type="button" className="primary-btn m-3" onClick={review}>
        {training("review")}
      </button>
      {!rows.length && <p className="p-4 text-muted-foreground">{t("empty")}</p>}
      {rows.map((key) => {
        const item = marks[key];
        if (!item) return null;
        const surah = Math.floor(key / 1_000_000);
        return (
          <div key={key} className="flex items-center gap-2 border-b px-3 py-1">
            <button
              type="button"
              className="flex flex-1 items-center gap-3 rounded-xl p-2 text-start hover:bg-muted"
              onClick={() => {
                onClose();
                goTo(item.page);
              }}
            >
              <span
                className="size-3 shrink-0 rounded-full"
                style={{ backgroundColor: dot(item.color) }}
              />
              <span>
                <span className="quran-font block text-2xl">
                  {names[key] ?? t("wordNumber", { number: formatNumber(key % 1000) })}
                </span>
                <span className="text-sm text-muted-foreground">
                  {t("markLabel", {
                    name: catalog.surahs[surah - 1]?.name ?? formatNumber(surah),
                    ayah: formatNumber(Math.floor(key / 1000) % 1000),
                    page: formatNumber(item.page),
                  })}
                </span>
              </span>
            </button>
            <button
              type="button"
              className="icon-btn"
              aria-label={t("unmark")}
              onClick={() => mark(key, item.page)}
            >
              <X size={18} />
            </button>
          </div>
        );
      })}
    </Sheet>
  );
}
