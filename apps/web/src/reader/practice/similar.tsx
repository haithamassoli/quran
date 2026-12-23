import { ArrowLeft } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useMemo, useState } from "react";
import { formatNumber } from "@/lib/format";
import { PassageIndex, passageDifferences } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { readData } from "../data";
import { Choice, reference, rowClass } from "../navigation/common";
import { Sheet } from "../sheet";
import type { Ayah, Catalog, ReaderPage } from "../types";
import { usePracticeSettings } from "./settings";

type Pair = [Ayah, Ayah];
type Props = { catalog: Catalog; page: ReaderPage; start: number; onClose: () => void };

// Use the same lookup downloaded for offline search. Save only two references and an optional note.
function groupMatches(rows: Ayah[], page: ReaderPage) {
  const index = new PassageIndex(rows.map((row) => row.text));
  const here = new Set(page.words.map(({ key }) => Math.floor(key / 1000)));
  const groups = new Map<number, Pair[]>();
  rows.forEach((row, i) => {
    if (!here.has(row.key)) return;
    const pairs: Pair[] = [];
    for (const position of index.matches(i)) {
      const other = rows[position];
      if (other) pairs.push([row, other]);
    }
    if (pairs.length) groups.set(row.key, pairs);
  });
  return { groups, byKey: new Map(rows.map((row) => [row.key, row])) };
}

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

export function SimilarSheet({ catalog, page, start, onClose }: Props) {
  const t = useTranslations();
  const [data, setData] = useState<ReturnType<typeof groupMatches>>();
  const [failed, setFailed] = useState(false);
  const [saved, setSaved] = useState(false);
  const [source, setSource] = useState(start);
  const [position, setPosition] = useState<number | undefined>(start ? 0 : undefined);
  const { comparisons = {}, items, update } = usePracticeSettings();
  useEffect(() => {
    if (failed) return;
    const controller = new AbortController();
    readData<Ayah[]>("lookup", controller.signal)
      .then((rows) => {
        if (!controller.signal.aborted) setData(groupMatches(rows, page));
      })
      .catch(() => {
        if (!controller.signal.aborted) setFailed(true);
      });
    return () => controller.abort();
  }, [page, failed]);
  const list = data ? savedPairs(data.byKey, comparisons) : [];
  const pairs = saved ? list : (data?.groups.get(source) ?? []);
  const pair = position === undefined ? undefined : pairs[position];
  const label = ([a, b]: Pair) =>
    t("Similar.pair", { first: reference(catalog, a.key), second: reference(catalog, b.key) });
  return (
    <Sheet
      title={t("Similar.title")}
      onClose={onClose}
      actions={
        position !== undefined && (
          <button
            type="button"
            className="icon-btn"
            aria-label={t("Navigation.back")}
            onClick={() => setPosition(undefined)}
          >
            <ArrowLeft className="rtl:rotate-180" />
          </button>
        )
      }
    >
      {failed ? (
        <button
          type="button"
          className="pill m-4"
          onClick={() => {
            setFailed(false);
          }}
        >
          {t("Reader.retry")}
        </button>
      ) : !data ? (
        <p role="status" className="p-5">
          {t("Study.loading")}
        </p>
      ) : position === undefined ? (
        <>
          <Choice
            labels={[t("Similar.page"), t("Similar.saved")]}
            second={saved}
            onChange={setSaved}
          />
          <div className="settles px-3 pb-4" key={String(saved)}>
            {!saved && (
              <p className="px-3 py-2 text-sm leading-relaxed text-muted-foreground">
                {t("Similar.hint")}
              </p>
            )}
            {saved
              ? list.map((item, i) => (
                  <button
                    key={pairId(item)}
                    type="button"
                    className={rowClass}
                    onClick={() => setPosition(i)}
                  >
                    {label(item)}
                  </button>
                ))
              : Array.from(data.groups.keys(), (key) => (
                  <button
                    key={key}
                    type="button"
                    className={rowClass}
                    onClick={() => {
                      setSource(key);
                      setPosition(0);
                    }}
                  >
                    {reference(catalog, key)}
                  </button>
                ))}
            {!(saved ? list.length : data.groups.size) && (
              <p className="p-3">{t(saved ? "Similar.none_saved" : "Similar.empty")}</p>
            )}
          </div>
        </>
      ) : pair ? (
        <>
          {pairs.length > 1 && (
            <div className="flex items-center justify-between px-4 py-1">
              <button
                className="min-h-11 px-2 text-primary"
                type="button"
                disabled={position === 0}
                onClick={() => setPosition(position - 1)}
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
                onClick={() => setPosition(position + 1)}
              >
                {t("Study.next")}
              </button>
            </div>
          )}
          <Comparison
            key={pairId(pair)}
            pair={pair}
            byKey={data.byKey}
            catalog={catalog}
            reviewing={saved}
            label={label(pair)}
            note={comparisons[pairId(pair)]}
            onSave={(note) => {
              const next = { ...comparisons };
              if (note === undefined) {
                delete next[pairId(pair)];
                if (saved) setPosition(undefined);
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
      ) : (
        <p className="p-5">{t("Similar.empty")}</p>
      )}
    </Sheet>
  );
}

type ComparisonProps = {
  pair: Pair;
  byKey: Map<number, Ayah>;
  catalog: Catalog;
  reviewing: boolean;
  label: string;
  note: string | undefined;
  onSave: (note?: string) => void;
};

function Comparison({ pair, byKey, catalog, reviewing, label, note, onSave }: ComparisonProps) {
  const t = useTranslations("Similar");
  const [a, b] = pair;
  const diff = useMemo(() => passageDifferences(a.text, b.text), [a.text, b.text]);
  const identical = !diff.some((row) => row.some(Boolean));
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
