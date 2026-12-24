import { Toggle } from "@ui-sdk/react/toggle";
import { Download, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useRef, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { downloadedTafsirAuthor, type TafsirCategory } from "@/lib/quran";
import { ChoiceGroup } from "../choice-group";
import { SearchField } from "../search-field";
import { Sheet } from "../sheet";
import { createStore } from "../store";
import type { Catalog } from "../types";
import { extraBooks } from "./catalog";
import type { Tafsir } from "./choices";
import { downloadBook, removeBook } from "./downloads";
import { categoryOf, groupShelved, searchShelved } from "./shelves";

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

/**
 * The books to download, under the categories of TafsirShelves in shared/core. A category's chip shows it alone; a
 * search looks in all of them and lists the best match first.
 */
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
  const [query, setQuery] = useState("");
  const [only, setOnly] = useState<TafsirCategory | "">("");
  const body = useRef<HTMLDivElement>(null);
  // With the books of the app itself, which have nothing to download: a category without them would look incomplete,
  // and a search for «الطبري» would find nothing.
  const books: Listed[] = [
    ...catalog.books,
    ...extraBooks.map((entry) => ({
      book: entry.book,
      name: t(entry.title),
      author: downloadedTafsirAuthor(entry.book),
      extra: entry,
    })),
  ];
  const shelves = groupShelved(books);
  const searching = query.trim() !== "";
  const found = searching ? searchShelved(books, query) : [];
  const row = ({ extra, ...entry }: Listed) => (
    <Row
      key={entry.book}
      entry={entry}
      extra={extra}
      installed={tafsir.installed.includes(entry.book)}
      state={progress[entry.book]}
      category={searching}
      confirming={confirm === entry.book}
      onConfirm={setConfirm}
      onEnqueue={(remove) => extra && enqueue(extra, catalog, remove)}
    />
  );
  return (
    <Sheet title={t("manager")} onClose={onClose} size="full" bodyRef={body}>
      <SearchField
        label={t("searchBooks")}
        hint={t("searchBooksHint")}
        query={query}
        onQuery={(text) => {
          setQuery(text);
          // The best match is at the top, and the list may be scrolled when the next letter comes.
          body.current?.scrollTo({ top: 0 });
        }}
      />
      {!searching && (
        <ChoiceGroup
          className="flex shrink-0 gap-2 overflow-x-auto px-4 pb-2"
          aria-label={t("categories")}
          value={only}
          onChange={(value) => setOnly(value as TafsirCategory | "")}
        >
          {["" as const, ...shelves.map(({ category }) => category)].map((category) => (
            <Toggle
              key={category}
              value={category}
              className={`shrink-0 text-sm ${category === only ? "primary-btn" : "pill"}`}
            >
              {category ? t(`category.${category}`) : t("allCategories")}
            </Toggle>
          ))}
        </ChoiceGroup>
      )}
      <div className="px-4 pb-4">
        {tafsir.storageFailed && (
          <p role="alert" className="py-3 text-destructive">
            {t("storageFailed")}
          </p>
        )}
        {/* Here before its first text: a screen reader may miss a status that comes together with its words. */}
        <p role="status" className={searching && !found.length ? "py-6 text-center" : "sr-only"}>
          {searching &&
            (found.length
              ? t("bookMatches", { count: found.length, formatted: formatNumber(found.length) })
              : t("noBookMatch"))}
        </p>
        {searching
          ? found.length > 0 && <div className={card}>{found.map(row)}</div>
          : shelves
              .filter(({ category }) => !only || category === only)
              .map(({ category, items }) => (
                <section key={category} aria-label={t(`category.${category}`)} className="pt-4">
                  <h3 className="font-medium text-primary">{t(`category.${category}`)}</h3>
                  <p className="mb-2 text-sm text-muted-foreground">
                    {t(`categoryAbout.${category}`)}
                  </p>
                  <div className={card}>{items.map(row)}</div>
                </section>
              ))}
      </div>
    </Sheet>
  );
}

type Extra = (typeof extraBooks)[number];
type Listed = { book: number; name: string; author: string; extra?: Extra };

const card = "divide-y rounded-2xl bg-card px-4";

/** One book: its name and author, and its download, progress or deletion, or that the app has it ([extra] missing). A result also says its [category]. */
function Row({
  entry,
  extra,
  installed,
  state,
  category,
  confirming,
  onConfirm,
  onEnqueue,
}: {
  entry: Omit<Listed, "extra">;
  extra?: Extra;
  installed: boolean;
  state?: Progress;
  category: boolean;
  confirming: boolean;
  onConfirm: (book?: number) => void;
  onEnqueue: (remove: boolean) => void;
}) {
  const t = useTranslations("Study");
  const { book, name, author } = entry;
  const deleting = confirming && installed;
  return (
    <div className="flex min-h-15 items-center justify-between gap-2 py-2">
      <div>
        {deleting ? t("deleting", { name }) : name}
        <p className="text-sm text-muted-foreground">
          {category && `${t(`category.${categoryOf(entry)}`)} · `}
          {author}
        </p>
        {extra && "download" in extra && !installed && (
          <p className="text-sm text-muted-foreground">
            {t("largeDownload", { size: formatNumber(extra.download) })}
          </p>
        )}
        {(state === "downloadFailed" || state === "deleteFailed") && (
          <p role="alert" className="text-sm text-destructive">
            {t(state)}
          </p>
        )}
      </div>
      {!extra ? (
        <span className="shrink-0 text-xs text-muted-foreground">{t("bundled")}</span>
      ) : state === "queued" ? (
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
          <button type="button" className="pill" onClick={() => onConfirm(undefined)}>
            {t("cancel")}
          </button>
          <button
            type="button"
            className="pill text-destructive"
            onClick={() => {
              onConfirm(undefined);
              onEnqueue(true);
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
          onClick={() => (installed ? onConfirm(book) : onEnqueue(false))}
        >
          {installed ? <Trash2 size={19} /> : <Download size={19} />}
        </button>
      )}
    </div>
  );
}
