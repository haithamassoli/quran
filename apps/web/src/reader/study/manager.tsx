import { Download, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { Sheet } from "../sheet";
import { createStore } from "../store";
import type { Catalog } from "../types";
import { extraBooks } from "./catalog";
import type { Tafsir } from "./choices";
import { downloadBook, removeBook } from "./downloads";

// A single queue outlives the sheet. Only the manager subscribes to per-chapter progress.
type Progress = number | "queued" | "downloadFailed" | "deleteFailed";
const states = createStore<Record<number, Progress>>({});
function update(book: number, state?: Progress) {
  const next = { ...states.snapshot() };
  if (state === undefined) delete next[book];
  else next[book] = state;
  states.update(next);
}

let queue = Promise.resolve();
function enqueue(entry: (typeof extraBooks)[number], catalog: Catalog, remove: boolean) {
  const { book } = entry;
  update(book, "queued");
  queue = queue.then(async () => {
    update(book, 0);
    try {
      if (remove) await removeBook(book);
      else await downloadBook(entry, catalog, (percent) => update(book, percent));
      window.dispatchEvent(new Event("tafsir-change"));
      update(book);
    } catch {
      update(book, remove ? "deleteFailed" : "downloadFailed");
    }
  });
}

export function Manager({
  catalog,
  tafsir,
  onClose,
}: {
  catalog: Catalog;
  tafsir: Tafsir;
  onClose: () => void;
}) {
  const t = useTranslations("Study");
  const [confirm, setConfirm] = useState<number>();
  const progress = useSyncExternalStore(states.subscribe, states.snapshot, states.snapshot);
  return (
    <Sheet title={t("manager")} onClose={onClose}>
      <div className="divide-y px-4 pb-4">
        {tafsir.storageFailed && (
          <p role="alert" className="py-3 text-destructive">
            {t("storageFailed")}
          </p>
        )}
        {extraBooks.map((entry) => {
          const { book } = entry;
          const name = t(entry.title);
          const installed = tafsir.installed.includes(book);
          const state = progress[book];
          const deleting = book === confirm && installed;
          return (
            <div key={book} className="flex min-h-15 items-center justify-between gap-2 py-2">
              <div>
                {deleting ? t("deleting", { name }) : name}
                {"download" in entry && !installed && (
                  <p className="text-sm text-muted-foreground">
                    {t("largeDownload", { size: formatNumber(entry.download) })}
                  </p>
                )}
                {(state === "downloadFailed" || state === "deleteFailed") && (
                  <p role="alert" className="text-sm text-destructive">
                    {t(state)}
                  </p>
                )}
              </div>
              {state === "queued" ? (
                <span className="shrink-0 text-xs text-muted-foreground">{t(state)}</span>
              ) : typeof state === "number" ? (
                <div className="w-16 shrink-0 text-center text-xs text-primary">
                  <progress
                    className="h-1.5 w-full accent-primary"
                    aria-label={t("download", { name })}
                    value={state}
                    max={100}
                  />
                  {formatNumber(state)}٪
                </div>
              ) : deleting ? (
                <div className="flex shrink-0 gap-1">
                  <button type="button" className="pill" onClick={() => setConfirm(undefined)}>
                    {t("cancel")}
                  </button>
                  <button
                    type="button"
                    className="pill text-destructive"
                    onClick={() => {
                      setConfirm(undefined);
                      enqueue(entry, catalog, true);
                    }}
                  >
                    {t("confirm")}
                  </button>
                </div>
              ) : (
                <button
                  type="button"
                  className="icon-btn shrink-0"
                  aria-label={t(installed ? "delete" : "download", { name })}
                  onClick={() => (installed ? setConfirm(book) : enqueue(entry, catalog, false))}
                >
                  {installed ? <Trash2 size={19} /> : <Download size={19} />}
                </button>
              )}
            </div>
          );
        })}
      </div>
    </Sheet>
  );
}
