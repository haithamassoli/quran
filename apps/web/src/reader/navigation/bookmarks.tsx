import { Toggle } from "@ui-sdk/react/toggle";
import { Bookmark, Check, CircleMinus, History, Info, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { typedDirection } from "@/lib/typed-direction";
import { ChoiceGroup } from "../choice-group";
import { Sheet } from "../sheet";
import { useBookName } from "../study/choices";
import type { Ayah, Catalog } from "../types";
import { reference, rowClass, StorageError, surahNames } from "./common";
import { colors, type NavigationProps, placeOn, type Slot } from "./library";
import { placedAt } from "./saved";

export function SlotEditor({
  library,
  onClose,
  slot,
  ayah,
  book,
  onPlaced,
}: Pick<NavigationProps, "library" | "onClose"> & {
  slot?: Slot;
  ayah?: Ayah;
  /** With [ayah]: the new bookmark goes on this tafsir of it. */
  book?: number;
  onPlaced?: () => void;
}) {
  const t = useTranslations("Navigation");
  const [name, setName] = useState(slot?.name ?? "");
  const [color, setColor] = useState(
    slot?.color ?? colors.find((c) => !library.slots.some((s) => s.color === c)) ?? "red",
  );
  return (
    <Sheet title={t(slot ? "editBookmark" : "addBookmark")} onClose={onClose}>
      <form
        className="grid gap-4 p-4"
        onSubmit={(event) => {
          event.preventDefault();
          const placed = ayah ? placeOn(ayah, book) : slot?.placed;
          if (
            library.saveSlot({
              ...slot,
              id: slot?.id ?? Date.now(),
              color,
              name: name.trim(),
              placed,
            })
          )
            (onPlaced ?? onClose)();
        }}
      >
        {library.error && <StorageError />}
        <label className="grid gap-2">
          {t("bookmarkName")}
          <input
            type="text"
            dir={typedDirection(name)}
            className="rounded-xl border border-input px-3"
            placeholder={t(`color.${color}`)}
            value={name}
            onChange={(event) => setName(event.target.value)}
          />
        </label>
        <ChoiceGroup
          className="flex flex-wrap justify-evenly"
          aria-label={t("bookmarkColor")}
          value={color}
          onChange={(c) => setColor(c as typeof color)}
        >
          {colors.map((c) => (
            <Toggle className="icon-btn" key={c} value={c} aria-label={t(`color.${c}`)}>
              <span
                className="grid size-8 place-items-center rounded-full text-white"
                style={{ backgroundColor: `var(--bookmark-${c})` }}
              >
                {color === c && <Check aria-hidden="true" />}
              </span>
            </Toggle>
          ))}
        </ChoiceGroup>
        <div className="flex justify-end gap-2">
          <button type="button" className="pill" onClick={onClose}>
            {t("cancel")}
          </button>
          <button type="submit" className="primary-btn">
            {t("done")}
          </button>
        </div>
      </form>
    </Sheet>
  );
}

/** The name a bookmark goes by in a sentence: its own, or that of its colour. */
export function useSlotName() {
  const t = useTranslations("Navigation");
  return (slot: Slot) => slot.name || t("bookmark", { color: t(`color.${slot.color}`) });
}

export function SlotButton({
  catalog,
  slot,
  onClick,
  quick,
}: {
  catalog: Catalog;
  slot: Slot;
  onClick?: () => void;
  quick?: boolean;
}) {
  const t = useTranslations("Navigation");
  const bookName = useBookName(catalog);
  const slotName = useSlotName();
  const { placed, color, name } = slot;
  return (
    <button
      type="button"
      disabled={!onClick}
      className={`${rowClass} min-w-0 disabled:opacity-100 disabled:hover:bg-transparent`}
      onClick={onClick}
    >
      <Bookmark
        aria-hidden="true"
        className="shrink-0"
        color={`var(--bookmark-${color})`}
        fill={placed ? `var(--bookmark-${color})` : "none"}
      />
      <span className="min-w-0">
        <bdi className="block truncate font-medium">
          {quick ? slotName(slot) : name || t(`color.${color}`)}
        </bdi>
        {placed && (
          <span className="block text-sm text-muted-foreground">
            {placedAt(placed.at)} · {reference(catalog, placed.key)} ·{" "}
            {t("page", { page: formatNumber(placed.page) })}
          </span>
        )}
        {placed?.book !== undefined && (
          <span className="block text-sm text-primary">{bookName(placed.book)}</span>
        )}
      </span>
    </button>
  );
}

export function NewSlot({ onClick }: { onClick: () => void }) {
  const t = useTranslations("Navigation");
  return (
    <button type="button" className={`${rowClass} text-primary`} onClick={onClick}>
      <Plus aria-hidden="true" />
      {t("new")}
    </button>
  );
}

export function Bookmarks({ library, catalog, page, goTo, openTafsir }: NavigationProps) {
  const t = useTranslations("Navigation");
  const slotName = useSlotName();
  const [editing, setEditing] = useState(false);
  const [editor, setEditor] = useState<Slot | "new">();
  const recent = library.history
    .filter(
      (row, index, list) =>
        row.page !== page.page && list.findIndex((other) => row.page === other.page) === index,
    )
    .slice(0, 3);

  return (
    <div className="settles min-h-0 flex-1 overflow-y-auto p-3">
      <div className="flex items-center justify-between ps-3">
        <h3 className="font-semibold">{t("bookmarks")}</h3>
        <button type="button" className="pill text-primary" onClick={() => setEditing(!editing)}>
          {t(editing ? "done" : "edit")}
        </button>
      </div>
      {library.slots.map((slot) => {
        const name = slotName(slot);
        const placed = slot.placed;
        return (
          <div key={slot.id} className="flex items-center border-b">
            {editing && (
              <button
                type="button"
                className="appears icon-btn shrink-0 text-destructive"
                aria-label={t("remove", { name })}
                onClick={() => library.removeSlot(slot)}
              >
                <CircleMinus aria-hidden="true" />
              </button>
            )}
            <SlotButton
              catalog={catalog}
              slot={slot}
              onClick={
                placed && !editing
                  ? () =>
                      // A bookmark on a tafsir opens that tafsir, where the reader stopped.
                      placed.book !== undefined
                        ? openTafsir(placed.page, placed.key, placed.book)
                        : goTo(placed.page, placed.key)
                  : undefined
              }
            />
            {editing && (
              <button
                type="button"
                className="appears icon-btn shrink-0 text-primary"
                aria-label={t("rename", { name })}
                onClick={() => setEditor(slot)}
              >
                <Info aria-hidden="true" />
              </button>
            )}
          </div>
        );
      })}
      {editing && <NewSlot onClick={() => setEditor("new")} />}
      {!editing && !library.slots.length && (
        <p className="p-3 text-muted-foreground">{t("emptyBookmarks")}</p>
      )}
      {editor && (
        <SlotEditor
          slot={editor === "new" ? undefined : editor}
          library={library}
          onClose={() => setEditor(undefined)}
        />
      )}
      {recent.length > 0 && <h3 className="mt-5 px-3 py-2 font-semibold">{t("recent")}</h3>}
      {recent.map((row) => {
        const title = surahNames(catalog, row.page);
        const juz = catalog.juz.findLast((j) => j.page <= row.page)?.juz;
        return (
          <div key={row.page} className="flex items-center">
            {editing && (
              <button
                type="button"
                className="appears icon-btn shrink-0 text-destructive"
                aria-label={t("forget", { name: title })}
                onClick={() => library.forget(row)}
              >
                <CircleMinus aria-hidden="true" />
              </button>
            )}
            <button
              type="button"
              className={rowClass}
              disabled={editing}
              onClick={() => goTo(row.page)}
            >
              <History aria-hidden="true" className="shrink-0 text-primary" />
              <span>
                {title}
                <span className="block text-sm text-muted-foreground">
                  {placedAt(row.at)} ·{" "}
                  {t(row.start === row.page ? "page" : "pageRange", {
                    page: formatNumber(row.page),
                    start: formatNumber(row.start),
                  })}
                  {juz && ` · ${t("part", { number: formatNumber(juz) })}`}
                </span>
              </span>
            </button>
          </div>
        );
      })}
    </div>
  );
}
