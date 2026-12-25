import { ArrowDown, ArrowUp, ChevronRight, Download, GripVertical } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { SearchField } from "../search-field";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import type { Tafsir } from "./choices";
import { Manager } from "./manager";
import { groupShelved, searchShelved } from "./shelves";

/** With this many tafsirs on the device or fewer, a search would only stand over a list that shows at a glance. */
const SEARCH_ABOVE = 8;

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
  const [query, setQuery] = useState("");
  const { available, selected, choose } = tafsir;
  const ids = selected.map(({ book }) => book);
  function move(from: number, to: number) {
    const id = ids[from];
    if (id === undefined || to < 0 || to >= ids.length) return;
    const next = [...ids];
    next.splice(from, 1);
    next.splice(to, 0, id);
    choose(next);
  }
  const searching = available.length > SEARCH_ABOVE && query.trim() !== "";
  const found = searching ? searchShelved(available, query) : [];
  const check = ({ book, name }: Tafsir["available"][number]) => {
    const chosen = ids.includes(book);
    return (
      <label key={book} className="flex min-h-12 flex-1 cursor-pointer items-center gap-3">
        <input
          className="size-5 shrink-0 accent-primary"
          type="checkbox"
          checked={chosen}
          onChange={() => choose(chosen ? ids.filter((id) => id !== book) : [...ids, book])}
        />
        {name}
      </label>
    );
  };
  // The Quran text alone is the text mushaf now («المصحف النصي» in the mode menu), not a row here.
  const chosen = (
    <div className="pt-2 pb-3">
      <h3 className="mb-2 text-sm font-medium text-primary">{t("selected")}</h3>
      {!selected.length && <p className="text-sm text-muted-foreground">{t("none")}</p>}
      {selected.map((item, i) => (
        <fieldset
          aria-label={item.name}
          key={item.book}
          className="flex min-h-12 items-center"
          onDragOver={(event) => event.preventDefault()}
          onDrop={(event) => {
            const source = event.dataTransfer.getData("application/x-book");
            if (source) move(ids.indexOf(Number(source)), i);
          }}
        >
          {check(item)}
          {selected.length > 1 && (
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
                disabled={i + 1 === selected.length}
                onClick={() => move(i, i + 1)}
              >
                <ArrowDown size={17} />
              </button>
              <span
                role="img"
                aria-label={item.name}
                draggable
                onDragStart={(event) =>
                  event.dataTransfer.setData("application/x-book", String(item.book))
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
  const others = groupShelved(available.filter(({ book }) => !ids.includes(book)));
  return (
    <>
      <Sheet title={t("picker")} beside="left" onClose={onClose}>
        {available.length > SEARCH_ABOVE && (
          <SearchField
            label={t("searchBooks")}
            hint={t("searchBooksHint")}
            query={query}
            onQuery={setQuery}
          />
        )}
        <div className="px-4 pb-3">
          {searching ? (
            <div className="pb-3">
              {found.map(check)}
              {!found.length && (
                <p role="status" className="py-4 text-center text-muted-foreground">
                  {t("noBookOnDevice")}
                </p>
              )}
            </div>
          ) : (
            <>
              {chosen}
              {others.length > 0 && (
                <div className="border-t py-3">
                  <h3 className="text-sm font-medium text-primary">{t("others")}</h3>
                  {others.map(({ category, items }) => (
                    <section key={category} aria-label={t(`category.${category}`)} className="pt-3">
                      <h4 className="text-sm text-muted-foreground">{t(`category.${category}`)}</h4>
                      {items.map(check)}
                    </section>
                  ))}
                </div>
              )}
            </>
          )}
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
