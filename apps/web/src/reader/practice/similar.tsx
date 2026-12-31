import { ArrowLeft, ChevronDown } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { PassageIndex, passageDifferences, SimilarBook } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { readData } from "../data";
import { useMemorizedBook } from "../hifz/store";
import { Choice, reference, rowClass } from "../navigation/common";
import { type Beside, Sheet } from "../sheet";
import { CardOfTable, FirstFew, PlaceRow, Rules, Source } from "../similar/card";
import { readSimilarPage } from "../similar/cards";
import type { SimilarPage } from "../similar/pages";
import { indexOf, loadTable, type SimilarCard, type SimilarTable, tableOf } from "../similar/table";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { useRead } from "../use-read";
import { practicePreferences, usePracticeSettings } from "./settings";

type Pair = [Ayah, Ayah];
type Props = {
  catalog: Catalog;
  /** The page whose ayahs «آيات الصفحة» lists. */
  page: Pick<ReaderPage, "words">;
  /** The ayah it opens on, 0 for the page. */
  start: number;
  /** The word of that ayah it was opened for, whose cards come first. */
  word?: number;
  /** Places of the card it was opened for, all of them or some, which comes before the others. */
  first?: number[];
  /** The ayah it opens beside that one, to compare the two at once. */
  against?: number;
  /** Opened from a list of its own or a lesson: the way back is out, not to «آيات الصفحة». */
  alone?: boolean;
  /**
   * The number of that page, for the cards to come with the server's answer for it, 10 KB, and not with the whole table
   * and every ayah. Left out where these are needed anyway, and often here already.
   */
  byPage?: number;
  /** Beside the page it was opened from, where it is not the memorization's. */
  beside?: Beside;
  onClose: () => void;
};

/** The ayahs of the Quran, and what they resemble. */
function lookupOf(rows: Ayah[]) {
  const index = new PassageIndex(rows.map((row) => row.text));
  const at = new Map(rows.map((row, i) => [row.key, i]));
  return {
    rows,
    byKey: new Map(rows.map((row) => [row.key, row])),
    /** The ayahs whose wording is close to that of [key], the closest first. */
    matches: (key: number): Ayah[] => {
      const position = at.get(key);
      if (position === undefined) return [];
      return index.matches(position).flatMap((other) => rows[other] ?? []);
    },
  };
}
type Lookup = ReturnType<typeof lookupOf>;

/** The same of the ayahs of one page alone, from the server's answer for it. */
function lookupOfPage({ table, ayahs, matches }: SimilarPage) {
  const byKey = new Map(ayahs.map((row) => [row.key, row]));
  const data: Lookup = {
    rows: ayahs,
    byKey,
    matches: (key) => (matches[key] ?? []).flatMap((other) => byKey.get(other) ?? []),
  };
  return { data, table: tableOf(new SimilarBook(table), ayahs) };
}

// Save only two references and an optional note.
function pairId([first, second]: Pair) {
  return [first.key, second.key].sort((a, b) => a - b).join("|");
}

function savedPairs(byKey: Map<number, Ayah>, notes: Record<string, string>) {
  const pairs: Pair[] = [];
  for (const id of Object.keys(notes)) {
    const [a, b] = id.split("|");
    const first = byKey.get(Number(a));
    const second = byKey.get(Number(b));
    if (first && second && first.key < second.key && pairId([first, second]) === id)
      pairs.push([first, second]);
  }
  return pairs;
}

/** The cards of an ayah, and what the wording alone suggests besides the places they name. */
function resembling(
  data: Lookup,
  table: SimilarTable | undefined,
  key: number,
  word?: number,
  first?: number[],
) {
  const here = data.byKey.get(key);
  const cards = (here && table?.cards(key, word)) ?? [];
  const places = (card: (typeof cards)[number]) => card.places.map((place) => place.key);
  // The cards of fewer places come first: that with nothing more than these is the one, where there is one.
  const asked = first && cards.find((card) => first.every((key) => places(card).includes(key)));
  const covered = new Set(cards.flatMap(places));
  const suggested = data.matches(key).filter((row) => !covered.has(row.key));
  return {
    cards: asked ? [asked, ...cards.filter((card) => card !== asked)] : cards,
    /** The card it was opened for. */
    asked,
    suggested: here ? suggested.map((row): Pair => [here, row]) : [],
  };
}

/**
 * The answer for [page], or the whole table and the ayahs: without a page, for [all] of the Quran, and where that answer
 * does not come, as in a mushaf downloaded for offline. The table may be missing (an older download, offline): the
 * wording still answers.
 */
function useSimilar(page: number | undefined, all: boolean) {
  const part = useRead(() => readSimilarPage(page ?? 0).then(lookupOfPage), page !== undefined);
  const whole = all || page === undefined || part.failed;
  const { data, failed, retry } = useRead(
    (signal) => readData<Ayah[]>("texts/ayahs", signal).then(lookupOf),
    whole,
  );
  const [book, setBook] = useState<SimilarBook | null>();
  const asking = whole && book === undefined;
  useEffect(() => {
    if (!asking) return;
    let current = true;
    loadTable().then(
      (book) => current && setBook(book),
      () => current && setBook(null),
    );
    return () => {
      current = false;
    };
  }, [asking]);
  const table = useMemo(() => (book && data ? tableOf(book, data.rows) : undefined), [book, data]);
  if (part.data && !all) return { ...part.data, failed: false, retry };
  return {
    data: asking ? undefined : data,
    table,
    failed,
    retry: () => {
      if (part.failed) part.retry();
      retry();
    },
    // Asked for again, it keeps what is on screen until it is here.
    retryTable:
      book === null
        ? () =>
            loadTable().then(setBook, () => {
              // Still none: the message stays.
            })
        : undefined,
  };
}

/** What is compared: one of the saved pairs or of the suggestions, or the ayah and a place of its card. */
type Compared = { of: "saved" | "suggested"; at: number } | { of: "card"; keys: [number, number] };

/**
 * «المتشابهات»: the scholars' cards of an ayah, then what the wording alone suggests; or the ayahs of a page that have
 * either, and the pairs saved for review. A place opens beside the ayah to be told apart from it by heart.
 */
export function SimilarSheet({
  catalog,
  page,
  start,
  word,
  first,
  against,
  alone,
  byPage,
  beside,
  onClose,
}: Props) {
  const t = useTranslations();
  const [saved, setSaved] = useState(false);
  // The pairs saved for review may be of any two ayahs.
  const { data, table, failed, retry, retryTable } = useSimilar(byPage, saved);
  const [source, setSource] = useState(start);
  const [compared, compare] = useState<Compared | undefined>(
    against ? { of: "card", keys: [start, against] } : undefined,
  );
  /** The ayah whose other places the reader unfolded, or folded. */
  const [unfolded, unfold] = useState<{ source: number; open: boolean }>();
  const known = useMemorizedBook();
  const { comparisons = {}, update } = usePracticeSettings();
  const found = useMemo(() => {
    if (!data || !source) return undefined;
    return source === start
      ? resembling(data, table, source, word, first)
      : resembling(data, table, source);
  }, [data, table, source, start, word, first]);
  const list = data ? savedPairs(data.byKey, comparisons) : [];
  // Without a card the suggestions are all there is: the first one opens by itself.
  const shown = compared ?? (found && !found.cards.length ? { of: "suggested", at: 0 } : undefined);
  const pairs = !shown
    ? []
    : shown.of === "card"
      ? [shown.keys.flatMap((key) => data?.byKey.get(key) ?? [])].filter(
          (pair): pair is Pair => pair.length === 2,
        )
      : shown.of === "saved"
        ? list
        : (found?.suggested ?? []);
  const position = shown && "at" in shown ? shown.at : 0;
  const pair = pairs[position];
  // The reader should know what no scholar has looked at.
  const unreviewed =
    shown?.of === "suggested" ||
    (shown?.of === "card" && pair !== undefined && !table?.pair(pair[0].key, pair[1].key));
  const cards = found?.cards ?? [];
  const elsewhere = (card: SimilarCard) => card.places.filter(({ key }) => key !== source);
  const memorized = (key: number) => known?.memorizes(indexOf(key)) === true;
  const mine = cards.filter((card) => elsewhere(card).some(({ key }) => memorized(key)));
  // Without a place the reader memorized there is one list, as for a reader who keeps no record.
  const others = mine.length ? cards.filter((card) => !mine.includes(card)) : [];
  const open =
    unfolded?.source === source
      ? unfolded.open
      : // What it was opened for is in sight: its card, or that of its word when no memorized one is as close to it.
        others.some((card) => card === found?.asked) ||
        (others.some((card) => card.closest) && !mine.some((card) => card.closest));
  const cardOf = (card: SimilarCard, few?: number) => (
    <CardOfTable
      key={card.places.map((place) => place.key).join()}
      catalog={catalog}
      card={card}
      here={source}
      few={few}
      onCompare={(key) => show({ of: "card", keys: [source, key] })}
    />
  );
  const label = ([a, b]: Pair) =>
    t("Similar.pair", { first: reference(catalog, a.key), second: reference(catalog, b.key) });
  // The cards are where they were left when the reader comes back from a comparison.
  const body = useRef<HTMLDivElement>(null);
  const left = useRef(0);
  const place = shown ? "pair" : source ? "cards" : "page";
  useLayoutEffect(() => {
    body.current?.scrollTo(0, place === "cards" ? left.current : 0);
    if (place === "page") left.current = 0;
  }, [place]);
  const waiting = failed ? (
    <button type="button" className="pill m-4" onClick={retry}>
      {t("Reader.retry")}
    </button>
  ) : data ? undefined : (
    <p role="status" className="p-5">
      {t("Study.loading")}
    </p>
  );
  function show(next: Compared) {
    left.current = body.current?.scrollTop ?? 0;
    compare(next);
  }
  function back() {
    // What it opened on has nothing of the sheet behind it.
    if (alone && (against ? compared : source === start && !compared)) return onClose();
    if (!compared || !(found?.cards.length || compared.of === "saved")) setSource(0);
    compare(undefined);
  }
  return (
    <Sheet
      title={t("Similar.title")}
      onClose={onClose}
      beside={beside}
      bodyRef={body}
      actions={
        data &&
        place !== "page" && (
          <button
            type="button"
            className="icon-btn"
            aria-label={t("Navigation.back")}
            onClick={back}
          >
            <ArrowLeft className="rtl:rotate-180" />
          </button>
        )
      }
    >
      {/* «للمراجعة» may be the first to ask for the table. With no pair in it there is nothing to miss. */}
      {retryTable && !failed && (!saved || list.length > 0) && (
        <div className="flex flex-wrap items-center gap-2 px-6 pt-3">
          <p role="status">{t("Similar.noTable")}</p>
          <button type="button" className="pill" onClick={retryTable}>
            {t("Reader.retry")}
          </button>
        </div>
      )}
      {waiting && !saved ? (
        waiting
      ) : !source && !shown ? (
        <>
          <Choice
            labels={[t("Similar.page"), t("Similar.saved")]}
            second={saved}
            onChange={setSaved}
          />
          <div className="settles px-3 pb-4" key={String(saved)}>
            {saved
              ? (waiting ?? (
                  <>
                    {list.map((item, i) => (
                      <button
                        key={pairId(item)}
                        type="button"
                        className={rowClass}
                        onClick={() => compare({ of: "saved", at: i })}
                      >
                        {label(item)}
                      </button>
                    ))}
                    {!list.length && <p className="p-3">{t("Similar.none_saved")}</p>}
                  </>
                ))
              : data && (
                  <PageAyahs
                    catalog={catalog}
                    page={page}
                    data={data}
                    table={table}
                    onOpen={setSource}
                  />
                )}
          </div>
        </>
      ) : pair && data ? (
        <>
          {pairs.length > 1 && shown && "at" in shown && (
            <div className="flex items-center justify-between px-4 py-1">
              <button
                className="min-h-11 px-2 text-primary"
                type="button"
                disabled={position === 0}
                onClick={() => compare({ of: shown.of, at: position - 1 })}
              >
                {t("Study.previous")}
              </button>
              <span className="text-sm" aria-live="polite">
                {t("Similar.count", {
                  current: formatNumber(position + 1),
                  total: formatNumber(pairs.length),
                })}
              </span>
              <button
                className="min-h-11 px-2 text-primary"
                type="button"
                disabled={position === pairs.length - 1}
                onClick={() => compare({ of: shown.of, at: position + 1 })}
              >
                {t("Study.next")}
              </button>
            </div>
          )}
          {unreviewed && (
            <h3 className="px-5 pt-3 text-sm text-muted-foreground">{t("Similar.suggested")}</h3>
          )}
          <Comparison
            key={pairId(pair)}
            pair={pair}
            byKey={data.byKey}
            table={table}
            catalog={catalog}
            reviewing={saved}
            label={label(pair)}
            note={comparisons[pairId(pair)]}
            onSave={(note) => {
              // As stored now: a sync may have brought notes this screen does not show yet.
              const { comparisons = {}, items } = practicePreferences();
              const next = { ...comparisons };
              if (note === undefined) {
                delete next[pairId(pair)];
                if (saved) compare(undefined);
              } else next[pairId(pair)] = note;
              const progress = { ...items };
              if (note !== undefined && comparisons[pairId(pair)] === undefined) {
                for (const row of pair)
                  if (progress[row.key]?.mastered)
                    progress[row.key] = { ...progress[row.key], mastered: false };
              }
              update({ comparisons: next, items: progress });
            }}
          />
        </>
      ) : found?.cards.length ? (
        <div className="settles space-y-3 p-4 pt-3" key={source}>
          {mine.length ? (
            <>
              <h3 className="px-1 text-sm font-medium text-muted-foreground">
                {t("Similar.memorized")}
              </h3>
              {/* What the heading says is there is in sight; the card's other places wait behind its button. */}
              {mine.map((card) => {
                const here = card.places.filter(({ key }) => key === source);
                const own = elsewhere(card).filter(({ key }) => memorized(key));
                const rest = elsewhere(card).filter(({ key }) => !memorized(key));
                const near = [...here, ...own];
                return cardOf({ ...card, places: [...near, ...rest] }, near.length);
              })}
              {others.length > 0 && (
                <button
                  type="button"
                  className="flex min-h-14 w-full items-center justify-between gap-3 rounded-2xl bg-card px-4 text-start font-medium hover:bg-accent"
                  aria-expanded={open}
                  onClick={() => unfold({ source, open: !open })}
                >
                  {t("Similar.elsewhere", {
                    count: formatNumber(
                      new Set(others.flatMap(elsewhere).map(({ key }) => key)).size,
                    ),
                  })}
                  <ChevronDown
                    aria-hidden="true"
                    className={`size-5 shrink-0 text-muted-foreground transition-transform ${open ? "rotate-180" : ""}`}
                  />
                </button>
              )}
              {open && others.map((card) => cardOf(card))}
            </>
          ) : (
            cards.map((card) => cardOf(card))
          )}
          {found.suggested.length > 0 && (
            <section className="rounded-2xl bg-card p-1">
              <h3 className="px-3 pt-2.5 pb-1 text-sm text-muted-foreground">
                {t("Similar.suggested")}
              </h3>
              <FirstFew items={found.suggested}>
                {(item) => (
                  <PlaceRow
                    key={item[1].key}
                    catalog={catalog}
                    place={item[1].key}
                    onClick={() => show({ of: "suggested", at: found.suggested.indexOf(item) })}
                  >
                    <span className="quran-font line-clamp-2 text-xl leading-[1.9]">
                      {item[1].text}
                    </span>
                  </PlaceRow>
                )}
              </FirstFew>
            </section>
          )}
          <Source />
        </div>
      ) : (
        <p className="p-5">{t("Similar.empty")}</p>
      )}
    </Sheet>
  );
}

/** The ayahs of the page that have a card or a suggestion. */
function PageAyahs({
  catalog,
  page,
  data,
  table,
  onOpen,
}: Pick<Props, "catalog" | "page"> & {
  data: Lookup;
  table?: SimilarTable;
  onOpen: (key: number) => void;
}) {
  const t = useTranslations("Similar");
  const keys = useMemo(() => {
    const here = new Set(page.words.map(({ key }) => Math.floor(key / 1000)));
    return Array.from(here).filter((key) => table?.has(key) || data.matches(key).length);
  }, [page, data, table]);
  return (
    <>
      <p className="px-3 py-2 text-sm leading-relaxed text-muted-foreground">{t("hint")}</p>
      {keys.map((key) => (
        <button key={key} type="button" className={rowClass} onClick={() => onOpen(key)}>
          {reference(catalog, key)}
        </button>
      ))}
      {!keys.length && <p className="p-3">{t("empty")}</p>}
    </>
  );
}

type ComparisonProps = {
  pair: Pair;
  byKey: Map<number, Ayah>;
  table?: SimilarTable;
  catalog: Catalog;
  reviewing: boolean;
  label: string;
  note: string | undefined;
  onSave: (note?: string) => void;
};

function Comparison({
  pair,
  byKey,
  table,
  catalog,
  reviewing,
  label,
  note,
  onSave,
}: ComparisonProps) {
  const t = useTranslations("Similar");
  const [a, b] = pair;
  const diff = useMemo(() => passageDifferences(a.text, b.text), [a.text, b.text]);
  const identical = !diff.some((row) => row.some(Boolean));
  const notes = useMemo(() => table?.pair(a.key, b.key)?.notes ?? [], [table, a.key, b.key]);
  const rules = notes.map(({ rule }) => rule).filter(Boolean);
  const [testing, setTesting] = useState(reviewing || identical);
  const [editing, setEditing] = useState(false);
  return (
    <div className="settles space-y-3 p-4 pt-2">
      {identical && <p>{t("identical")}</p>}
      {pair.map((row, i) => {
        const next = byKey.get(row.key + 1);
        return (
          <div key={row.key} className="rounded-2xl bg-card p-4">
            <p className="text-sm text-primary">{reference(catalog, row.key)}</p>
            <p className="quran-font text-2xl leading-[1.9]">
              {Array.from(row.text.matchAll(/[^ ]+/g), ({ 0: word, index }, j) => (
                <span key={index}>
                  {j > 0 && " "}
                  {!diff[i]?.[j] ? (
                    word
                  ) : testing ? (
                    <span className="appears mx-0.5 inline-block w-7 border-b-2 border-primary" />
                  ) : (
                    <mark className="appears bg-primary/10 text-primary">{word}</mark>
                  )}
                </span>
              ))}
            </p>
            {identical &&
              !testing &&
              (next ? (
                <>
                  <p className="settles text-sm text-primary">{reference(catalog, next.key)}</p>
                  <p className="settles quran-font text-2xl leading-[1.9]">{next.text}</p>
                </>
              ) : (
                <p>{t("end")}</p>
              ))}
          </div>
        );
      })}
      {/* The rule says the words that a test hides. */}
      {!testing && rules.length > 0 && (
        <div className="settles space-y-3">
          <div className="rounded-2xl bg-card p-4">
            <Rules rules={rules} />
          </div>
          <Source />
        </div>
      )}
      {!testing && note && (
        <p dir="auto" className="whitespace-pre-wrap wrap-anywhere">
          {note}
        </p>
      )}
      <div className="flex flex-wrap items-center gap-2">
        <button type="button" className="primary-btn" onClick={() => setTesting(!testing)}>
          {t(testing ? "reveal" : "test")}
        </button>
        <button type="button" className="pill" onClick={() => setEditing(true)}>
          {t(note === undefined ? "save" : "edit")}
        </button>
      </div>
      {editing && (
        <Editor
          label={label}
          note={note}
          onClose={() => setEditing(false)}
          onSave={(value) => {
            setEditing(false);
            onSave(value);
          }}
        />
      )}
    </div>
  );
}

function Editor({
  label,
  note,
  onClose,
  onSave,
}: Pick<ComparisonProps, "label" | "note" | "onSave"> & { onClose: () => void }) {
  const t = useTranslations();
  const [draft, setDraft] = useState(note ?? "");
  const [deleting, setDeleting] = useState(false);
  const cancel = () => (deleting ? setDeleting(false) : onClose());
  return (
    <Sheet title={label} onClose={cancel} stays={deleting}>
      <div className="space-y-3 p-4">
        {deleting ? (
          <p>{t("Similar.confirm")}</p>
        ) : (
          <textarea
            dir={typedDirection(draft)}
            rows={3}
            aria-label={t("Similar.note")}
            placeholder={t("Similar.note")}
            className="w-full rounded-xl border bg-card p-3"
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
          />
        )}
        <div className="flex flex-wrap gap-2">
          <button
            className="primary-btn"
            type="button"
            onClick={() => onSave(deleting ? undefined : draft.trim())}
          >
            {t(deleting ? "Similar.remove" : "Navigation.save")}
          </button>
          <button className="pill" type="button" onClick={cancel}>
            {t("Navigation.cancel")}
          </button>
          {!deleting && note !== undefined && (
            <button
              type="button"
              className="ms-auto min-h-11 px-2 text-destructive"
              onClick={() => setDeleting(true)}
            >
              {t("Similar.remove")}
            </button>
          )}
        </div>
      </div>
    </Sheet>
  );
}
