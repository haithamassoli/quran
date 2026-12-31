import { Toggle } from "@ui-sdk/react/toggle";
import { Highlighter, Info, NotebookPen, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { annotationStatus, knownStatus, type Status } from "../annotations/status";
import {
  type Annotation,
  type AnnotationColor,
  annotationColors,
  useAnnotations,
} from "../annotations/store";
import { PassageText } from "../annotations/text";
import { ChoiceGroup } from "../choice-group";
import { useToday } from "../days";
import { useBookName } from "../study/choices";
import { MarkList, reference, StorageError } from "./common";
import type { NavigationProps } from "./library";
import { type MarkOrder, markGroups, orderWithin } from "./mark-groups";
import { MarkHeading, MarkOrderMenu } from "./mark-order";
import { date } from "./saved";
import "../annotations/annotations.css";

/**
 * «التظليلات» (native index `TafsirAnnotationsList`): every highlight and note the reader put on a tafsir passage,
 * filtered by colour and in the order the reader chose. A row opens the study sheet on that tafsir at its ayah, which
 * scrolls to the passage and flashes it. A passage the tafsir no longer reads the same («تغيّر النص») keeps its row,
 * its quotation and its note, and only such a row can be deleted here; the others are changed in the text itself.
 */
export function HighlightList({ catalog, openTafsir }: NavigationProps) {
  const t = useTranslations("Annotations");
  const n = useTranslations("Navigation");
  const { all, failed, loaded, store } = useAnnotations();
  const [filter, setFilter] = useState<AnnotationColor | "">("");
  const bookName = useBookName(catalog);
  const [chosen, setChosen] = useState<MarkOrder>("newest");
  const list = useRef<HTMLDivElement>(null);
  const today = useToday();
  if (!loaded) return null;
  const colored = all.some((row) => row.color);
  const order = orderWithin(chosen, colored);
  // Given up for good, as in «الملاحظات», and with the last highlight too.
  if (order !== chosen) setChosen(order);
  if (!all.length)
    return (
      <div className="settles grid min-h-0 flex-1 content-start justify-items-center gap-4 overflow-y-auto p-6 text-center">
        {failed && <StorageError />}
        <span className="mt-6 grid size-24 place-items-center rounded-[2rem] bg-[var(--mark-tonal)] text-[var(--mark-tonal-ink)]">
          <Highlighter aria-hidden="true" className="size-11" />
        </span>
        <h3 className="text-xl font-semibold">{t("empty")}</h3>
        <p className="max-w-80 text-muted-foreground">{t("emptyHint")}</p>
        <ul className="grid w-full max-w-80 gap-2 rounded-2xl bg-card p-4 text-start">
          {annotationColors.map((color) => (
            <li key={color} className="flex items-center gap-3" data-color={color}>
              <span aria-hidden="true" className="size-3 rounded-full bg-[var(--mark-ink)]" />
              {t(color)}
            </li>
          ))}
        </ul>
      </div>
    );
  const shown = filter ? all.filter((row) => row.color === filter) : all;
  const groups = markGroups(shown, order, date.format, ({ key, updatedAt, color }) => ({
    key,
    at: updatedAt,
    color,
  }));
  return (
    <>
      {failed && <StorageError />}
      <div className="flex shrink-0 items-center gap-2 py-2 pe-4">
        <ChoiceGroup
          className="flex min-w-0 gap-2 overflow-x-auto ps-4"
          aria-label={t("filter")}
          value={filter}
          onChange={(value) => setFilter(value as AnnotationColor | "")}
        >
          {(["", ...annotationColors] as const).map((color) => (
            <Toggle
              key={color || "all"}
              value={color}
              data-color={color || undefined}
              className="annotation-chip"
            >
              {color && (
                <span aria-hidden="true" className="size-3 rounded-full bg-[var(--mark-ink)]" />
              )}
              {color ? t(color) : n("all")}
            </Toggle>
          ))}
        </ChoiceGroup>
        <MarkOrderMenu
          label={n("highlightsOrder")}
          order={order}
          colored={colored}
          onChange={setChosen}
        />
      </div>
      <MarkList
        rows={all.length}
        ref={list}
        className="settles min-h-0 flex-1 overflow-y-auto px-4 pb-4"
        // The top of the list again for another filter or another order.
        key={`${filter}-${order}`}
      >
        {shown.length ? (
          groups.map((group) => (
            <section key={group.day ?? group.color ?? "none"} className="mark-group">
              <MarkHeading group={group} today={today} />
              {group.rows.map((row) => (
                <Row
                  key={row.id}
                  row={row}
                  entry={store.entry(row.key, row.book)}
                  root={list}
                  name={bookName(row.book)}
                  place={reference(catalog, row.key)}
                  onOpen={() => openTafsir(row.page, row.key, row.book, { annotation: row.id })}
                  onDelete={() => void store.remove(row.id)}
                />
              ))}
            </section>
          ))
        ) : (
          <p className="p-5 text-center text-muted-foreground">{t("emptyFilter")}</p>
        )}
      </MarkList>
    </>
  );
}

/** «تغيّر النص»: the tafsir no longer has the passage of this row. */
export function ChangedBadge() {
  const t = useTranslations("Annotations");
  return (
    <span className="inline-flex items-center gap-1 rounded-full bg-muted px-2 py-0.5 text-xs font-medium">
      <Info aria-hidden="true" className="size-3.5" />
      {t("changed")}
    </span>
  );
}

/** Deletes a row whose passage is gone: the text, where the others are changed, has no place for it any more. */
export function RemoveChanged({ onDelete }: { onDelete: () => void }) {
  const t = useTranslations("Annotations");
  return (
    <button
      type="button"
      className="icon-btn size-12 shrink-0 self-center text-destructive"
      aria-label={t("remove")}
      title={t("remove")}
      onClick={onDelete}
    >
      <Trash2 aria-hidden="true" />
    </button>
  );
}

/**
 * Whether [row] is drawn in its tafsir among the annotations of its [entry], asked once the row is in sight of
 * [root], and again when one of them changes. Nothing is asked without a row: «الملاحظات» has notes on whole ayahs too.
 */
export function useStatus(
  row: Annotation | undefined,
  entry: readonly Annotation[],
  root: React.RefObject<HTMLDivElement | null>,
) {
  const element = useRef<HTMLDivElement>(null);
  const [status, setStatus] = useState<Status | undefined>(() =>
    row ? knownStatus(row, entry) : undefined,
  );
  useEffect(() => {
    const node = element.current;
    const known = row && knownStatus(row, entry);
    if (!node || !row || known) {
      setStatus(known);
      return;
    }
    let live = true;
    const observer = new IntersectionObserver(
      (entries) => {
        if (!entries.some((entry) => entry.isIntersecting)) return;
        observer.disconnect();
        void annotationStatus(row, entry).then((found) => {
          if (live) setStatus(found);
        });
      },
      { root: root.current, rootMargin: "200px 0px" },
    );
    observer.observe(node);
    return () => {
      live = false;
      observer.disconnect();
    };
  }, [row, entry, root]);
  return { element, status };
}

function Row({
  row,
  entry,
  root,
  name,
  place,
  onOpen,
  onDelete,
}: {
  row: Annotation;
  entry: readonly Annotation[];
  root: React.RefObject<HTMLDivElement | null>;
  name: string;
  place: string;
  onOpen: () => void;
  onDelete: () => void;
}) {
  const t = useTranslations("Annotations");
  const { element, status } = useStatus(row, entry, root);
  const changed = status === "changed";
  return (
    <div ref={element} className="annotation-row" data-color={row.color ?? undefined}>
      <button type="button" className="annotation-row-open" onClick={onOpen}>
        <span className="flex items-center gap-2 text-[0.8125rem] font-semibold">
          {row.color ? (
            <span
              aria-hidden="true"
              className="size-3 shrink-0 rounded-full bg-[var(--mark-ink)]"
            />
          ) : (
            <NotebookPen
              aria-hidden="true"
              className="size-4 shrink-0 text-[var(--mark-note-ink)]"
            />
          )}
          {t(row.color ?? "note")}
          {changed && <ChangedBadge />}
          <span className="ms-auto font-normal text-muted-foreground">{place}</span>
        </span>
        <span
          className={`annotation-row-quote ${changed ? "text-muted-foreground" : ""}`}
          data-plain={changed || !row.color ? "" : undefined}
        >
          <span>
            <PassageText text={row.quote} />
          </span>
        </span>
        <span className="text-[0.8125rem] font-semibold text-primary">{name}</span>
        {row.note && (
          <span className="flex items-start gap-2 border-t pt-2 text-sm">
            <NotebookPen
              aria-hidden="true"
              className="mt-0.5 size-4 shrink-0 text-[var(--mark-note-ink)]"
            />
            <bdi className="-mb-1 line-clamp-2 pb-1 wrap-anywhere whitespace-pre-wrap">
              {row.note}
            </bdi>
          </span>
        )}
      </button>
      {changed && <RemoveChanged onDelete={onDelete} />}
    </div>
  );
}
