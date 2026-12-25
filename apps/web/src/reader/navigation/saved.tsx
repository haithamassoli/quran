import { NotebookPen, Star, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { formatNumber } from "@/lib/format";
import { typedDirection } from "@/lib/typed-direction";
import { useAnnotations } from "../annotations/store";
import { PassageText } from "../annotations/text";
import { Sheet } from "../sheet";
import { useBookName } from "../study/choices";
import type { Ayah } from "../types";
import { Choice, reference, rowClass, StorageError } from "./common";
import { allNotes, type NavigationProps, type Note, type Saved } from "./library";
import "../annotations/annotations.css";

const date = new Intl.DateTimeFormat("ar-u-ca-gregory-nu-arab");
const time = new Intl.DateTimeFormat("ar-u-nu-arab", { timeStyle: "short", hour12: true });

export function placedAt(at: number) {
  return date.format(at) === date.format() ? time.format(at) : date.format(at);
}

export function NoteEditor({
  library,
  catalog,
  item,
  note,
  book,
  heading,
  onClose,
}: Pick<NavigationProps, "library" | "catalog" | "onClose"> & {
  item: Saved | Ayah;
  note?: Saved;
  /** The tafsir the note is on; the ayah's own note without one. */
  book?: number;
  /** What the note is on, «المختصر في التفسير · البقرة: ٦٧» for a tafsir; the ayah's reference otherwise. */
  heading?: string;
}) {
  const t = useTranslations("Navigation");
  const [draft, setDraft] = useState(note?.note ?? "");
  const [deleting, setDeleting] = useState(false);
  const title = heading ?? reference(catalog, item.key);
  return (
    <Sheet
      title={t(note ? "editNote" : "addNote")}
      onClose={() => (deleting ? setDeleting(false) : onClose())}
      stays={deleting}
    >
      <form
        className="grid gap-4 p-4"
        onSubmit={(event) => {
          event.preventDefault();
          if (deleting && note) {
            if (library.removeAyah(note)) onClose();
          } else if (draft.trim() && library.saveAyah(item, draft.trim(), book)) onClose();
        }}
      >
        {library.error && <StorageError />}
        {deleting ? (
          <p>{t("confirmDelete", { reference: title })}</p>
        ) : (
          <label className="grid gap-2">
            {title}
            <textarea
              dir={typedDirection(draft)}
              rows={5}
              className="w-full resize-y rounded-xl border border-input p-3"
              value={draft}
              onChange={(event) => setDraft(event.target.value)}
            />
          </label>
        )}
        <div className="flex items-center justify-end gap-2">
          {note && !deleting && (
            <button
              type="button"
              className="icon-btn me-auto text-destructive"
              onClick={() => setDeleting(true)}
              aria-label={t("deleteNote")}
            >
              <Trash2 aria-hidden="true" />
            </button>
          )}
          <button
            type="button"
            className="pill"
            onClick={() => (deleting ? setDeleting(false) : onClose())}
          >
            {t("cancel")}
          </button>
          <button
            type="submit"
            className={deleting ? "pill text-destructive" : "primary-btn"}
            disabled={!deleting && !draft.trim()}
          >
            {t(deleting ? "deleteNote" : "save")}
          </button>
        </div>
      </form>
    </Sheet>
  );
}

/** «المفضلة»: the ayahs and the tafsirs starred. */
export function Favorites(props: NavigationProps) {
  return <SavedList {...props} entries={props.library.saved.filter((r) => r.note === undefined)} />;
}

/** «الملاحظات»: every note, those on a passage of a tafsir included, which come from a storage of their own. */
export function Notes(props: NavigationProps) {
  const { all, failed, loaded } = useAnnotations();
  if (!loaded) return null;
  return (
    <>
      {failed && <StorageError />}
      <SavedList {...props} notes entries={allNotes(props.library.saved, all)} />
    </>
  );
}

/**
 * The rows of «المفضلة» or «الملاحظات». A tafsir's row names it, and opens the study sheet on that tafsir instead of
 * the page; a passage's quotes it on its highlight, and the sheet scrolls to it. Such a note is changed there, in the
 * text, as the highlight it belongs to.
 */
function SavedList({
  library,
  catalog,
  goTo,
  openTafsir,
  notes = false,
  entries,
}: NavigationProps & { notes?: boolean; entries: Note[] }) {
  const t = useTranslations("Navigation");
  const bookName = useBookName(catalog);
  const [pages, setPages] = useState(false);
  const [filter, setFilter] = useState("");
  const [editing, setEditing] = useState<Saved>();
  if (!entries.length)
    return (
      <p className="p-5 text-center text-muted-foreground">
        {t(notes ? "emptyNotes" : "emptyFavorites")}
      </p>
    );
  const rows = pages ? entries.toSorted((a, b) => a.key - b.key) : entries;
  const group = (entry: Saved) =>
    pages ? t("page", { page: formatNumber(entry.page) }) : date.format(entry.at);
  const choices = new Set(rows.map(group));
  const active = choices.has(filter) ? filter : "";
  return (
    <>
      <Choice
        labels={[t("date"), t("pages")]}
        second={pages}
        onChange={(value) => {
          setPages(value);
          setFilter("");
        }}
      />
      <select
        className="mx-4 min-h-11 shrink-0 rounded-xl bg-card px-3 text-primary"
        value={active}
        onChange={(event) => setFilter(event.target.value)}
        aria-label={t(pages ? "pages" : "date")}
      >
        <option value="">{t(pages ? "allPages" : "allDates")}</option>
        {Array.from(choices, (key) => (
          <option key={key}>{key}</option>
        ))}
      </select>
      <div className="settles min-h-0 flex-1 overflow-y-auto p-3" key={`${pages}-${active}`}>
        {rows
          .filter((row) => !active || group(row) === active)
          .map((row) => (
            <div
              key={row.passage?.id ?? `${row.key}:${row.book ?? ""}`}
              className="flex items-center gap-1 border-b"
            >
              <button
                className={`${rowClass} min-w-0`}
                type="button"
                onClick={() =>
                  row.book !== undefined
                    ? openTafsir(
                        row.page,
                        row.key,
                        row.book,
                        row.passage && { annotation: row.passage.id },
                      )
                    : goTo(row.page, row.key)
                }
              >
                <span className="min-w-0">
                  <span className="block font-medium">{reference(catalog, row.key)}</span>
                  {row.book !== undefined && (
                    <span className="block text-sm text-primary">{bookName(row.book)}</span>
                  )}
                  {row.passage && (
                    <span
                      className="annotation-row-quote mt-1"
                      data-color={row.passage.color ?? undefined}
                      data-plain={row.passage.color ? undefined : ""}
                    >
                      <span>
                        <PassageText text={row.passage.quote} />
                      </span>
                    </span>
                  )}
                  {row.note && (
                    <bdi className="mt-1 line-clamp-4 pb-1 wrap-anywhere whitespace-pre-wrap">
                      {row.note}
                    </bdi>
                  )}
                  <span className="text-sm text-muted-foreground">
                    {t("page", { page: formatNumber(row.page) })} · {date.format(row.at)}
                  </span>
                </span>
              </button>
              {!row.passage && (
                <button
                  type="button"
                  className="icon-btn shrink-0 text-primary"
                  aria-label={t(notes ? "editNote" : "unstar")}
                  onClick={() => (notes ? setEditing(row) : library.removeAyah(row))}
                >
                  {notes ? (
                    <NotebookPen aria-hidden="true" />
                  ) : (
                    <Star aria-hidden="true" fill="currentColor" />
                  )}
                </button>
              )}
            </div>
          ))}
      </div>
      {editing && (
        <NoteEditor
          library={library}
          catalog={catalog}
          item={editing}
          note={editing}
          book={editing.book}
          heading={
            editing.book === undefined
              ? undefined
              : t("tafsirHeading", {
                  name: bookName(editing.book),
                  reference: reference(catalog, editing.key),
                })
          }
          onClose={() => setEditing(undefined)}
        />
      )}
    </>
  );
}
