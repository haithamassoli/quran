import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { checkGroupOfClass, vowelId } from "@/lib/quran";
import type messages from "../../../messages/ar.json";
import { readData } from "../data";
import { reference, StorageError } from "../navigation/common";
import { pageOf } from "../page-of";
import type { Catalog, ReaderPage, Word } from "../types";
import { TakePlayer } from "./player";
import type { Note, Result } from "./progress";
import type { Recording } from "./recorder";
import { usePracticeSettings } from "./settings";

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
  recording?: Recording;
  retry: () => void;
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
    [t("similarCount"), formatNumber(result.similar.length)],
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
      className="min-h-11 rounded-lg text-primary"
      disabled={confirmed}
      onClick={() => track("confirm", id)}
    >
      {t(confirmed ? "confirmed" : id % 1000 ? "confirm" : "mistake")}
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
      className="min-h-11 rounded-lg text-primary"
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
      <li className="flex items-center justify-between gap-3 rounded-2xl bg-card px-4 py-1">
        <span className="flex min-w-0 flex-wrap items-center gap-x-3 opacity-60">
          {text}
          <span className="text-sm">{t("noteDismissed")}</span>
        </span>
        {button}
      </li>
    );
  return (
    <li className="rounded-2xl bg-card px-4 pt-2 pb-1">
      <div className="flex flex-wrap items-baseline justify-between gap-x-3">
        {text}
        <span className="py-1 text-sm text-muted-foreground">
          {t("noteAt", {
            ayah: formatNumber(Math.floor(note.key / 1000) % 1000),
            word: formatNumber(note.key % 1000),
          })}
        </span>
      </div>
      <h4 className="font-medium">{t(noteLabel(note))}</h4>
      <Explanation note={note} />
      <div className="flex flex-wrap gap-x-5">
        {button}
        <Confirm id={note.key} />
      </div>
    </li>
  );
}

/** A finished [take], or a saved [result] of an earlier one, whose sound and page are gone. */
export function Review({
  catalog,
  result,
  words,
  take,
}: {
  catalog: Catalog;
  result: Result;
  words?: Word[];
  take?: Take;
}) {
  const t = useTranslations();
  const { reports = [], update } = usePracticeSettings();
  const [failed, setFailed] = useState(false);
  const saved = reports.some((r) => r.date === result.date);
  const notes: TakeNote[] =
    take?.notes ??
    result.notes.map((note) => ({ id: `${note.key}-${note.kind ?? note.reason}`, note }));
  return (
    <div className="space-y-4">
      {take?.recording && <TakePlayer recording={take.recording} />}
      <Stats result={result} />
      {!result.verses && <p>{t("Practice.unheard")}</p>}
      {notes.length > 0 && (
        <section>
          <h3 className="mb-2 px-1 font-medium">
            {t("Practice.notes", { count: formatNumber(result.notes.length) })}
          </h3>
          <ul className="space-y-2">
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
      )}
      {result.similar.length > 0 && (
        <section className="divide-y rounded-2xl bg-card px-4">
          <p className="py-3 text-sm text-muted-foreground">{t("Training.ambiguous")}</p>
          {result.similar.map((key) => (
            <div key={key} className="flex flex-wrap items-center justify-between gap-2">
              {reference(catalog, key)}
              <Confirm id={key * 1000} />
            </div>
          ))}
        </section>
      )}
      {!notes.length && !result.similar.length && result.verses > 0 && (
        <p>{t("Practice.noNotes")}</p>
      )}
      {failed && <StorageError />}
      {take && (
        <div className="flex flex-wrap gap-2">
          <button className="primary-btn" type="button" onClick={take.retry}>
            {t("Training.retry")}
          </button>
          <button
            className="pill"
            type="button"
            disabled={saved}
            onClick={() => setFailed(!update({ reports: [result, ...reports].slice(0, 50) }))}
          >
            {t(saved && !failed ? "Training.saved" : "Training.save")}
          </button>
        </div>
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
      <Review result={result} catalog={catalog} words={words} />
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
