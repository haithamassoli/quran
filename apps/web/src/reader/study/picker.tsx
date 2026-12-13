import { ArrowDown, ArrowUp, ChevronRight, Download, GripVertical } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import type { Tafsir } from "./choices";
import { Manager } from "./manager";

export function TafsirPicker({
  catalog,
  tafsir,
  onClose,
}: {
  catalog: Catalog;
  tafsir: Tafsir;
  onClose: () => void;
}) {
  const t = useTranslations("Study");
  const [manager, setManager] = useState(false);
  const { available, selected, choose, only } = tafsir;
  const ids = selected.map(({ book }) => book);
  function move(from: number, to: number) {
    const id = ids[from];
    if (id === undefined || to < 0 || to >= ids.length) return;
    const next = [...ids];
    next.splice(from, 1);
    next.splice(to, 0, id);
    choose(next, false);
  }
  return (
    <>
      <Sheet title={t("picker")} onClose={onClose}>
        <div className="px-4 pb-3">
          <label className="flex min-h-14 cursor-pointer items-center gap-3 font-medium">
            <input
              className="size-5 accent-primary"
              type="checkbox"
              checked={only}
              onChange={() => choose(ids, !only)}
            />
            {t("quran")}
          </label>
          {only && <p className="mb-2 text-sm text-muted-foreground">{t("onlyHint")}</p>}
          <fieldset disabled={only} className="min-w-0 disabled:opacity-55">
            {(["selected", "others"] as const).map((section) => {
              const chosen = section === "selected";
              const items = chosen ? selected : available.filter(({ book }) => !ids.includes(book));
              if (!chosen && !items.length) return null;
              return (
                <div key={section} className="border-t py-3">
                  <h3 className="mb-2 text-sm font-medium text-primary">{t(section)}</h3>
                  {!items.length && <p className="text-sm text-muted-foreground">{t("none")}</p>}
                  {items.map(({ book, name }, i) => (
                    <fieldset
                      aria-label={name}
                      key={book}
                      className="flex min-h-12 items-center"
                      onDragOver={(event) => {
                        if (chosen && !only) event.preventDefault();
                      }}
                      onDrop={(event) => {
                        const source = event.dataTransfer.getData("application/x-book");
                        if (chosen && !only && source) move(ids.indexOf(Number(source)), i);
                      }}
                    >
                      <label className="flex min-h-12 flex-1 cursor-pointer items-center gap-3">
                        <input
                          className="size-5 shrink-0 accent-primary"
                          type="checkbox"
                          checked={chosen}
                          onChange={() =>
                            choose(chosen ? ids.filter((id) => id !== book) : [...ids, book], false)
                          }
                        />
                        {name}
                      </label>
                      {chosen && items.length > 1 && (
                        <>
                          <button
                            type="button"
                            className="icon-btn"
                            aria-label={t("moveUp")}
                            disabled={!i}
                            onClick={() => move(i, i - 1)}
                          >
                            <ArrowUp size={17} />
                          </button>
                          <button
                            type="button"
                            className="icon-btn"
                            aria-label={t("moveDown")}
                            disabled={i + 1 === items.length}
                            onClick={() => move(i, i + 1)}
                          >
                            <ArrowDown size={17} />
                          </button>
                          <span
                            role="img"
                            aria-label={name}
                            draggable={!only}
                            onDragStart={(event) =>
                              event.dataTransfer.setData("application/x-book", String(book))
                            }
                            className="hidden cursor-grab text-muted-foreground sm:block"
                          >
                            <GripVertical size={18} />
                          </span>
                        </>
                      )}
                    </fieldset>
                  ))}
                </div>
              );
            })}
          </fieldset>
          <button
            type="button"
            className="flex min-h-14 w-full items-center gap-3 border-t text-primary"
            onClick={() => setManager(true)}
          >
            <Download size={19} />
            {t("getMore")}
            <ChevronRight className="ms-auto rtl:rotate-180" size={17} />
          </button>
        </div>
      </Sheet>
      {manager && <Manager catalog={catalog} tafsir={tafsir} onClose={() => setManager(false)} />}
    </>
  );
}
