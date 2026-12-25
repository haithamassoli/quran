import { Check, ChevronRight, Mic, Plus, RotateCcw } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useMemo, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { checkGroupOfClass, vowelId } from "@/lib/quran";
import type messages from "../../../messages/ar.json";
import { readData } from "../data";
import { reference, StorageError } from "../navigation/common";
import { pageOf } from "../page-of";
import { placeName } from "../similar/card";
import type { Heard, SimilarTable } from "../similar/table";
import type { Catalog, ReaderPage, Word } from "../types";
import { TakeHero } from "./hero";
import { forgotten, mistakenWords, type Place } from "./metrics";
import type { Note, Result } from "./progress";
import { practicePreferences, usePracticeSettings } from "./settings";
import { SimilarSheet } from "./similar";
import "./review.css";

type Messages = typeof messages;

const detailedWarnings = [
  "short_vowel",
  "long_vowel",
  "vowel_length",
  "consonant_qaf_kaf",
  "consonant_sad_sin",
  "consonant_dad_dal",
  "consonant_ta_ta",
  "consonant_h_ha",
  "consonant_ain_hamza",
  "consonant_dhal_zay",
  "consonant_tha_sin",
  "consonant_zha_dhal",
  "consonant_kha_ha",
  "consonant_shin_sin",
  "consonant_other",
  "missing_shadda",
  "madd_natural",
  "tafkheem",
  "ghunna",
  "qalqalah",
] as const;

/** The message that names a note: its own class where it has one, else one of the four reasons. */
export const noteLabel = ({ reason, kind }: Note) =>
  detailedWarnings.find((label) => label === kind) ?? reason;

/** How to say a letter, by the letter the word has; the other letters share one tip. */
const letters = [..."قكصسضدطتحهعءغخذثظزش"] as (keyof Messages["Practice"]["letterTip"])[];
/** How to say what the other pronunciation notes are about. A change in the words needs no tip. */
const tips = [
  "short_vowel",
  "long_vowel",
  "vowel_length",
  "missing_shadda",
  "madd_natural",
  "tafkheem",
  "ghunna",
  "qalqalah",
] as const;
/** The elongations a note can measure; another one is only named. */
const madds = ["muttasil", "muttasil_waqf", "lazim", "aarid"] as const;
type Vowel = keyof Messages["Practice"]["vowel"];

/** What a note on pronunciation heard and what the word has, when it is one sound, and one tip on how to say it. */
function Explanation({ note: { kind, expected, heard, madd, held } }: { note: Note }) {
  const t = useTranslations("Practice");
  const sound = (sign: string) => {
    const vowel = vowelId(sign);
    return vowel ? t(`vowel.${vowel as Vowel}`) : sign;
  };
  const tip = tips.find((tip) => tip === kind);
  const letter = letters.find((letter) => letter === expected);
  const rule = madds.find((rule) => rule === madd);
  return (
    <>
      {expected && (
        <p>
          {heard
            ? t("slip", { heard: sound(heard), expected: sound(expected) })
            : t("slipLeftOut", { expected: sound(expected) })}
        </p>
      )}
      {rule && held && (
        <p>
          {t("madd", {
            held,
            formatted: formatNumber(held),
            wanted: t(`maddWanted.${rule}`),
          })}
        </p>
      )}
      {rule ? (
        <p className="text-sm text-muted-foreground">{t(`maddTip.${rule}`)}</p>
      ) : tip ? (
        <p className="text-sm text-muted-foreground">{t(`tip.${tip}`)}</p>
      ) : (
        kind &&
        checkGroupOfClass(kind) === "letters" && (
          <p className="text-sm text-muted-foreground">
            {letter ? t(`letterTip.${letter}`) : t("tip.letters")}
          </p>
        )
      )}
    </>
  );
}

/** A note of a finished take. [id] stays the same while the reader dismisses it and brings it back. */
export interface TakeNote {
  id: string;
  note: Note;
}

/** A take that has just ended, which the reader can still hear, correct and make again. */
interface Take {
  notes: TakeNote[];
  dismissed: ReadonlySet<string>;
  /** «ليس خطأً», and «تراجع». */
  toggle: (id: string) => void;
  /** What was heard of the passage. */
  place?: Place;
  /** Its player, when the browser could record it. */
  player?: ReactNode;
  /** What it says in «حفظي». After the notes, which it follows as the reader dismisses them. */
  grades?: ReactNode;
  /** Where the voice went. The order is of this take alone: a saved result does not have it. */
  heard: Heard;
  /** The table of similar passages with the ayahs, for the places the take mixed. */
  table: Promise<SimilarTable | undefined>;
  /** «حفظي» keeps one of those places, to ask about it again. */
  mixed: boolean;
  retry: () => void;
  /** Chooses a passage anew; without it the passage is settled. */
  another?: () => void;
}

function Stats({ result }: { result: Result }) {
  const t = useTranslations("Training");
  const entries = [
    [
      t("duration"),
      t("elapsed", {
        minutes: formatNumber(Math.floor(result.seconds / 60)),
        seconds: formatNumber(result.seconds % 60),
      }),
    ],
    [t("verses"), formatNumber(result.verses)],
    [t("hints"), formatNumber(result.hints)],
    [t("notes"), formatNumber(result.notes.length)],
  ];
  return (
    <dl className="rounded-2xl bg-card px-4 py-2">
      {entries.map(([label, value]) => (
        <div key={label} className="flex items-center justify-between gap-2 py-1.5">
          <dt>{label}</dt>
          <dd className="font-medium text-primary">{value}</dd>
        </div>
      ))}
    </dl>
  );
}

function Confirm({ id }: { id: number }) {
  const { items, track } = usePracticeSettings();
  const t = useTranslations("Training");
  const confirmed = items?.[Math.floor(id / 1000)]?.confirmed?.includes(id % 1000);
  return (
    <button
      type="button"
      className="pill tonal max-w-full"
      disabled={confirmed}
      onClick={() => track("confirm", id)}
    >
      {confirmed ? <Check aria-hidden /> : <Plus aria-hidden />}
      {t(confirmed ? "confirmed" : "confirm")}
    </button>
  );
}

function NoteCard({
  note,
  word,
  dismissed,
  toggle,
}: {
  note: Note;
  word?: Word;
  dismissed?: boolean;
  toggle?: () => void;
}) {
  const t = useTranslations("Practice");
  const text = word && <span className="quran-font text-3xl leading-relaxed">{word.text}</span>;
  const undo = useRef<HTMLButtonElement>(null);
  // The two states have a button each: the focus goes from the one that left to the one in its place.
  const moved = useRef(false);
  useEffect(() => {
    if (moved.current) undo.current?.focus();
    moved.current = false;
  });
  const button = toggle && (
    <button
      ref={undo}
      type="button"
      className="min-h-11 rounded-full px-3 font-medium text-primary"
      onClick={() => {
        moved.current = true;
        toggle();
      }}
    >
      {t(dismissed ? "restoreNote" : "dismissNote")}
    </button>
  );
  if (dismissed)
    return (
      <li className="flex items-center justify-between gap-3 py-1 ps-4 pe-1">
        <span className="flex min-w-0 flex-wrap items-center gap-x-3 opacity-60">
          {text}
          <span className="text-sm">{t("noteDismissed")}</span>
        </span>
        {button}
      </li>
    );
  return (
    <li className="space-y-1 px-4 pt-3 pb-3">
      {/* Side by side while both fit: some of the names are as long as the row. */}
      <div className="flex flex-wrap items-center justify-between gap-x-3">
        {text}
        <h4 className="note-kind" data-forgotten={forgotten(note) || undefined}>
          {t(noteLabel(note))}
        </h4>
      </div>
      <p className="text-sm text-muted-foreground">
        {t("noteAt", {
          ayah: formatNumber(Math.floor(note.key / 1000) % 1000),
          word: formatNumber(note.key % 1000),
        })}
      </p>
      <Explanation note={note} />
      <div className="flex flex-wrap items-center gap-2 pt-1">
        <Confirm id={note.key} />
        {button}
      </div>
    </li>
  );
}

/** The notes joined into one card. A saved result has none to dismiss. */
function Notes({
  notes,
  words,
  title,
  take,
}: {
  notes: TakeNote[];
  words?: Word[];
  title: string;
  take?: Pick<Take, "dismissed" | "toggle">;
}) {
  return (
    <section>
      <h3 className="mb-2 px-1 font-semibold">{title}</h3>
      <ul className="take-joined">
        {notes.map(({ id, note }) => (
          <NoteCard
            key={id}
            note={note}
            word={words?.find((w) => w.key === note.key)}
            dismissed={take?.dismissed.has(id)}
            toggle={take && (() => take.toggle(id))}
          />
        ))}
      </ul>
    </section>
  );
}

/** The places the take mixed, by the notes that still stand; `undefined` until the table is here, or cannot be. */
function useSlips({ heard, notes, dismissed, table: coming }: Take) {
  const [settled, settle] = useState<{ table?: SimilarTable }>();
  useEffect(() => {
    let current = true;
    void coming.then((table) => current && settle({ table }));
    return () => {
      current = false;
    };
  }, [coming]);
  return useMemo(() => {
    const standing = notes.filter(({ id }) => !dismissed.has(id)).map(({ note }) => note);
    return settled && (settled.table?.slips(heard, mistakenWords(standing)) ?? []);
  }, [settled, heard, notes, dismissed]);
}

/** «المتشابهات في تلاوتك»: where the voice went on in the twin of a place, or missed what tells the two apart. */
function Slips({
  catalog,
  words,
  slips,
  mixed,
}: {
  catalog: Catalog;
  words: Word[];
  slips: NonNullable<ReturnType<typeof useSlips>>;
  mixed: boolean;
}) {
  const t = useTranslations("Training");
  const [opened, open] = useState<(typeof slips)[number]>();
  if (!slips.length) return null;
  const said = ({ from, to, card }: (typeof slips)[number]) => {
    const names = { from: placeName(catalog, from) };
    if (to) return t("moved", { ...names, to: placeName(catalog, to) });
    const others = card.places.filter(({ key }) => key !== from);
    return others.length === 1 && others[0]
      ? t("mixedWord", { ...names, to: placeName(catalog, others[0].key) })
      : t("mixedWordOfMany", names);
  };
  return (
    <section className="settles">
      <h3 className="mb-2 px-1 font-semibold">{t("mixed")}</h3>
      <ul className="take-joined">
        {slips.map((slip) => (
          <li key={`${slip.from}-${slip.to}-${slip.card.places.map(({ key }) => key).join()}`}>
            <button
              type="button"
              className="flex w-full items-center gap-3 px-4 py-3 text-start"
              onClick={() => open(slip)}
            >
              <span className="min-w-0 flex-1">
                <span className="block font-medium">{said(slip)}</span>
                <span className="block leading-relaxed text-muted-foreground">
                  {slip.card.notes.find(({ rule }) => rule)?.rule}
                </span>
              </span>
              <ChevronRight
                aria-hidden
                className="size-5 shrink-0 text-muted-foreground rtl:rotate-180"
              />
            </button>
          </li>
        ))}
      </ul>
      {mixed && <p className="px-1 pt-2 text-sm text-muted-foreground">{t("mixedAgain")}</p>}
      {opened && (
        <SimilarSheet
          catalog={catalog}
          page={{ words }}
          start={opened.from}
          first={opened.card.places.map(({ key }) => key)}
          onClose={() => open(undefined)}
        />
      )}
    </section>
  );
}

/** The review of a [take] that has just ended, in the body of its sheet. [result] has the notes that still stand. */
export function Review({
  catalog,
  result,
  words,
  take,
}: {
  catalog: Catalog;
  result: Result;
  words: Word[];
  take: Take;
}) {
  const t = useTranslations();
  const { reports = [], update } = usePracticeSettings();
  const [failed, setFailed] = useState(false);
  const saved = reports.some((r) => r.date === result.date);
  const slips = useSlips(take);
  return (
    <>
      <div className="take-review">
        <TakeHero
          catalog={catalog}
          result={result}
          place={take.place}
          noted={take.notes.length > 0}
          slips={slips?.length}
          saved={saved && !failed}
          onSave={() => {
            // As stored now: a sync may have brought reports this screen does not show yet.
            const { reports = [] } = practicePreferences();
            setFailed(!update({ reports: [result, ...reports].slice(0, 50) }));
          }}
        />
        {failed && <StorageError />}
        {take.player}
        {take.notes.length > 0 && (
          <Notes notes={take.notes} words={words} title={t("Training.found")} take={take} />
        )}
        <Slips catalog={catalog} words={words} slips={slips ?? []} mixed={take.mixed} />
        {take.grades}
      </div>
      <div className="take-next">
        <button className="primary-btn" type="button" onClick={take.retry}>
          <RotateCcw aria-hidden />
          {t("Training.retry")}
        </button>
        {take.another && (
          <button className="pill tonal" type="button" onClick={take.another}>
            <Mic aria-hidden />
            {t("Practice.retry")}
          </button>
        )}
      </div>
    </>
  );
}

/** A saved [result] of an earlier take, whose sound and page are gone. */
function SavedReview({ result, words }: { result: Result; words?: Word[] }) {
  const t = useTranslations("Practice");
  const notes = result.notes.map((note) => ({
    id: `${note.key}-${note.kind ?? note.reason}`,
    note,
  }));
  return (
    <div className="space-y-4">
      <Stats result={result} />
      {notes.length > 0 ? (
        <Notes
          notes={notes}
          words={words}
          title={t("notes", { count: formatNumber(notes.length) })}
        />
      ) : (
        <p>{t(result.verses ? "noNotes" : "unheard")}</p>
      )}
    </div>
  );
}

/** The words the notes of a saved [result] are on: it keeps their places only, and the mushaf has the text. */
async function notedWords(catalog: Catalog, result: Result, signal: AbortSignal) {
  const ayahs = new Set(result.notes.map((note) => Math.floor(note.key / 1000)));
  const found = await Promise.all(
    Array.from(ayahs, (key) => pageOf(catalog, Math.floor(key / 1000), key % 1000)),
  );
  const pages = await Promise.all(
    Array.from(new Set(found), (page) =>
      // A page that cannot be read leaves its notes without their word, as all of them are without a mushaf.
      page ? readData<ReaderPage>(`page/${page}`, signal).catch(() => undefined) : undefined,
    ),
  );
  return pages.flatMap((page) => page?.words ?? []);
}

/** A saved [result], closed until it is asked for; only then are its words read. */
function SavedResult({ catalog, result }: { catalog: Catalog; result: Result }) {
  const [open, setOpen] = useState(false);
  const [words, setWords] = useState<Word[]>();
  useEffect(() => {
    if (!open) return;
    const controller = new AbortController();
    notedWords(catalog, result, controller.signal).then((words) => {
      if (!controller.signal.aborted) setWords(words);
    });
    return () => controller.abort();
  }, [open, catalog, result]);
  return (
    <details className="border-b pb-3" onToggle={(e) => setOpen(e.currentTarget.open)}>
      <summary className="cursor-pointer py-2">
        {result.surah && result.fromAyah && result.toAyah ? (
          <bdi>
            {reference(catalog, result.surah * 1000 + result.fromAyah)} –{" "}
            {formatNumber(result.toAyah)}
          </bdi>
        ) : result.first ? (
          reference(catalog, result.first)
        ) : null}
        {/* Apart from the ayah's number, or the two would be laid out as one run of digits. */}
        <bdi className="ms-3 text-sm text-muted-foreground">
          {new Date(result.date).toLocaleString("ar-u-nu-arab", {
            dateStyle: "medium",
            timeStyle: "short",
          })}
        </bdi>
      </summary>
      <SavedReview result={result} words={words} />
    </details>
  );
}

export function History({ catalog }: { catalog: Catalog }) {
  const { reports = [] } = usePracticeSettings();
  const t = useTranslations("Training");
  return (
    <div className="space-y-3">
      <p className="text-sm text-muted-foreground">{t(reports.length ? "history" : "empty")}</p>
      {reports.map((result) => (
        <SavedResult key={result.date} catalog={catalog} result={result} />
      ))}
    </div>
  );
}
