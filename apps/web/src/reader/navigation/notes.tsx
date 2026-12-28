import { Toggle, ToggleGroup } from "@ui-sdk/react/toggle";
import { ArrowDownUp, BookOpen, Highlighter, NotebookPen, Pencil } from "lucide-react";
import { useTranslations } from "next-intl";
import { useRef, useState } from "react";
import {
  AppMenuContent,
  AppMenuRadioItem,
  Menu,
  MenuRadioGroup,
  MenuTrigger,
} from "@/components/menu";
import { formatNumber } from "@/lib/format";
import { type Annotation, useAnnotations } from "../annotations/store";
import { PassageText } from "../annotations/text";
import { ChoiceGroup } from "../choice-group";
import { useToday } from "../days";
import { useBookName } from "../study/choices";
import { reference, StorageError } from "./common";
import { ChangedBadge, RemoveChanged, useStatus } from "./highlights";
import { allNotes, type NavigationProps, type Note, type Saved } from "./library";
import {
  isIn,
  type NoteGroup,
  type NoteOrder,
  type NoteScope,
  type NoteView,
  noteGroups,
  viewWithin,
} from "./note-groups";
import { date, NoteEditor } from "./saved";
import "../annotations/annotations.css";
import "./notes.css";

const NONE: readonly Annotation[] = [];

const orders = [
  ["newest", "notesNewest"],
  ["mushaf", "notesMushaf"],
  ["color", "notesColor"],
] as const;

/**
 * «الملاحظات» (native `index/NotesList.kt`): the notes on ayahs, on their tafsirs and on passages of these, which come
 * from a storage of their own, filtered by what they are on and in the order the reader chose. A card opens the page,
 * or the study sheet on the tafsir its note belongs to, which scrolls to the passage. Such a note is changed there, in
 * the text, as the highlight it belongs to; only when the text has changed under it is it deleted here.
 */
export function Notes({ library, catalog, goTo, openTafsir }: NavigationProps) {
  const t = useTranslations("Navigation");
  const { all, failed, loaded, store } = useAnnotations();
  const bookName = useBookName(catalog);
  const [chosen, setChosen] = useState<NoteView>({ scope: "all", order: "newest" });
  const [editing, setEditing] = useState<Saved>();
  const list = useRef<HTMLDivElement>(null);
  const today = useToday();
  if (!loaded) return null;
  const notes = allNotes(library.saved, all);
  const view = viewWithin(chosen, notes);
  // Given up for good: a filter that came back with the next note it fits would hide the others unasked.
  if (view.scope !== chosen.scope || view.book !== chosen.book || view.order !== chosen.order)
    setChosen(view);
  return (
    <>
      {failed && <StorageError />}
      {notes.length ? (
        <>
          <NoteFilters notes={notes} view={view} bookName={bookName} onChange={setChosen} />
          <div
            ref={list}
            className="settles min-h-0 flex-1 overflow-y-auto px-4 pb-4"
            // The top of the list again for another filter or another order.
            key={`${view.scope}-${view.book}-${view.order}`}
          >
            {noteGroups(notes, view, date.format).map((group) => (
              <section key={group.day ?? group.color ?? "none"} className="note-group">
                <GroupHeading group={group} today={today} />
                {group.notes.map((note) => (
                  <NoteCard
                    key={note.passage?.id ?? `${note.key}:${note.book ?? ""}`}
                    note={note}
                    entry={note.passage ? store.entry(note.key, note.passage.book) : NONE}
                    root={list}
                    book={note.book === undefined ? undefined : bookName(note.book)}
                    surah={catalog.surahs[Math.floor(note.key / 1000) - 1]?.name}
                    described={reference(catalog, note.key)}
                    // The heading of a day says it once for all its notes.
                    dated={view.order !== "newest"}
                    onOpen={() =>
                      note.book === undefined
                        ? goTo(note.page, note.key)
                        : openTafsir(
                            note.page,
                            note.key,
                            note.book,
                            note.passage && { annotation: note.passage.id },
                          )
                    }
                    onEdit={() => setEditing(note)}
                    onDelete={() => note.passage && void store.remove(note.passage.id)}
                  />
                ))}
              </section>
            ))}
          </div>
        </>
      ) : (
        <p className="p-5 text-center text-muted-foreground">{t("emptyNotes")}</p>
      )}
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

function NoteFilters({
  notes,
  view,
  bookName,
  onChange,
}: {
  notes: Note[];
  view: NoteView;
  bookName: (book: number) => string;
  onChange: (view: NoteView) => void;
}) {
  const t = useTranslations("Navigation");
  const onAyahs = notes.some((note) => isIn(note, "ayahs"));
  const onTafsirs = notes.some((note) => isIn(note, "tafsirs"));
  const noted = [...new Set(notes.flatMap((note) => note.book ?? []))];
  const books = noted
    .map((book) => [book, bookName(book)] as const)
    .filter(([, name]) => name)
    .toSorted(([, a], [, b]) => a.localeCompare(b, "ar"));
  // Without a colour that order would change nothing.
  const offered = orders.filter(
    ([order]) => order !== "color" || notes.some((note) => note.passage?.color),
  );
  const order = orders.find(([name]) => name === view.order) ?? orders[0];
  // Notes of one kind have nothing to be told apart by, and leave the place beside the order to the books.
  const mixed = onAyahs && onTafsirs;
  // A tafsir the app has no name for counts too: its notes are among those that the chip of another one hides.
  const bookChips = noted.length > 1 && books.length > 0 && (
    // A second press on a tafsir shows them all again.
    <ToggleGroup
      className="flex min-w-0 gap-2 overflow-x-auto ps-4"
      aria-label={t("notesBooks")}
      value={view.book === undefined ? [] : [String(view.book)]}
      onValueChange={([book]) =>
        onChange({
          scope: "tafsirs",
          book: book === undefined ? undefined : Number(book),
          order: view.order,
        })
      }
    >
      {books.map(([book, name]) => (
        <Toggle key={book} value={String(book)} className="annotation-chip">
          {name}
        </Toggle>
      ))}
    </ToggleGroup>
  );
  return (
    <div className="shrink-0 py-2">
      <div className="flex items-center gap-2 pe-4">
        {mixed ? (
          <ChoiceGroup
            className="flex min-w-0 gap-2 overflow-x-auto ps-4"
            aria-label={t("notesFilter")}
            value={view.scope}
            onChange={(scope) => onChange({ scope: scope as NoteScope, order: view.order })}
          >
            <Toggle value="all" className="annotation-chip">
              {t("all")}
            </Toggle>
            {/* The icons and the colours of the cards, so that a chip also says what those mean. */}
            <Toggle value="ayahs" className="annotation-chip">
              <NotebookPen aria-hidden="true" className="size-4 text-[var(--mark-note-ink)]" />
              {t("ayahs")}
            </Toggle>
            <Toggle value="tafsirs" className="annotation-chip">
              <BookOpen aria-hidden="true" className="size-4 text-[var(--mark-tonal-ink)]" />
              {t("tafsirs")}
            </Toggle>
          </ChoiceGroup>
        ) : (
          bookChips
        )}
        <Menu>
          <MenuTrigger
            className="icon-btn note-order ms-auto"
            aria-label={`${t("notesOrder")}: ${t(order[1])}`}
            title={t("notesOrder")}
            data-changed={view.order === "newest" ? undefined : ""}
          >
            <ArrowDownUp aria-hidden="true" />
          </MenuTrigger>
          <AppMenuContent side="bottom" align="end" className="w-52 rounded-2xl p-1.5">
            <MenuRadioGroup
              value={view.order}
              onValueChange={(value) => onChange({ ...view, order: value as NoteOrder })}
            >
              {offered.map(([name, label]) => (
                <AppMenuRadioItem key={name} value={name} closeOnSelect className="min-h-11 ps-3">
                  {t(label)}
                </AppMenuRadioItem>
              ))}
            </MenuRadioGroup>
          </AppMenuContent>
        </Menu>
      </div>
      {mixed && view.scope === "tafsirs" && bookChips}
    </div>
  );
}

/** The name of a local day, given by its number (days.ts), as `noteGroups` heads the notes of that day. */
function dayName(day: number) {
  const utc = new Date(day * 86400000);
  return date.format(new Date(utc.getUTCFullYear(), utc.getUTCMonth(), utc.getUTCDate()));
}

function GroupHeading({ group, today }: { group: NoteGroup; today: number }) {
  const t = useTranslations("Navigation");
  const a = useTranslations("Annotations");
  if (group.day !== undefined) {
    const name =
      group.day === dayName(today)
        ? t("today")
        : group.day === dayName(today - 1)
          ? t("yesterday")
          : group.day;
    return <h3>{name}</h3>;
  }
  if (group.color === undefined) return null;
  return (
    <h3 data-color={group.color ?? undefined}>
      {group.color && (
        <span aria-hidden="true" className="size-3 rounded-full bg-[var(--mark-ink)]" />
      )}
      {group.color ? a(group.color) : t("noColor")}
    </h3>
  );
}

/**
 * A note: its ayah on a coloured strip at the right edge, where the eye runs down the list to find it, and beside that
 * what the note is on, the passage and the reader's words. The strip and the icon say the kind of note: on an ayah, on
 * a tafsir, or on a passage in the colour of its highlight.
 */
function NoteCard({
  note,
  entry,
  root,
  book,
  surah,
  described,
  dated,
  onOpen,
  onEdit,
  onDelete,
}: {
  note: Note;
  entry: readonly Annotation[];
  root: React.RefObject<HTMLDivElement | null>;
  /** The tafsir the note is on; `undefined` for one on the ayah itself. */
  book?: string;
  surah?: string;
  /** The ayah in words, for a screen reader: the strip abbreviates it. */
  described: string;
  dated: boolean;
  onOpen: () => void;
  onEdit: () => void;
  onDelete: () => void;
}) {
  const t = useTranslations("Navigation");
  const a = useTranslations("Annotations");
  const { passage } = note;
  const { element, status } = useStatus(passage, entry, root);
  const changed = status === "changed";
  const Icon = passage?.color ? Highlighter : book === undefined ? NotebookPen : BookOpen;
  return (
    <div
      ref={element}
      className="note-card"
      data-color={passage?.color ?? undefined}
      data-on={book === undefined ? "ayah" : "tafsir"}
    >
      <button type="button" className="note-card-open" onClick={onOpen}>
        <span className="sr-only">
          {described}، {t("page", { page: formatNumber(note.page) })}
        </span>
        <span aria-hidden="true" className="note-strip">
          <span>{surah}</span>
          <span className="note-ayah">{formatNumber(note.key % 1000)}</span>
          <span>{t("pageShort", { page: formatNumber(note.page) })}</span>
        </span>
        <span className="note-body">
          <span className="note-subject">
            <span className="note-on">
              <Icon aria-hidden="true" />
              {/* The colour of the strip, in words for who does not see it. */}
              {passage?.color && <span className="sr-only">{a(passage.color)}</span>}
              <span className="truncate">{book ?? t("noteOnAyah")}</span>
            </span>
            {dated && <span className="note-day">{date.format(note.at)}</span>}
          </span>
          {changed && (
            <span>
              <ChangedBadge />
            </span>
          )}
          {passage && (
            <span className="note-quote">
              <PassageText text={passage.quote} />
            </span>
          )}
          {/* The room beside the button is the card's end, whichever way the note itself runs. */}
          <span className="note-text" data-beside={!passage || changed ? "" : undefined}>
            <bdi>{note.note}</bdi>
          </span>
        </span>
      </button>
      {passage && changed && <RemoveChanged onDelete={onDelete} />}
      {!passage && (
        <button
          type="button"
          className="icon-btn"
          aria-label={t("editNote")}
          title={t("editNote")}
          onClick={onEdit}
        >
          <Pencil aria-hidden="true" />
        </button>
      )}
    </div>
  );
}
