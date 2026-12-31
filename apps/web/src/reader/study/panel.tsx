import { Toggle } from "@ui-sdk/react/toggle";
import { useTranslations } from "next-intl";
import { type ReactNode, type RefObject, useEffect, useState } from "react";
import { formatNumber } from "@/lib/format";
import { ChoiceGroup } from "../choice-group";
import { readData } from "../data";
import type { Ayah, ReaderPage, Word } from "../types";
import { useReadAhead } from "./ahead";
import type { Tafsir } from "./choices";
import { Commentary } from "./commentary";
import { Library, Retry, showChip } from "./library";
import { type Edge, type Segment, type StudyChoices, shownTab } from "./tabs";
import { localDigits, present, readings } from "./text";

const wordStats = [
  "word_freq",
  "word_surahs",
  "word_ayahs",
  "word_rank",
  "root",
  "root_freq",
  "root_surahs",
  "root_ayahs",
  "root_rank",
] as const;
const surahStats = [
  "revelation_order",
  "period",
  "length_class",
  "opening",
  "ayah_count",
  "unique_ayah_count",
  "repeated_ayahs",
  "word_count",
  "longest_word",
  "most_frequent_words",
  "letter_count",
  "letters_missing",
  "letters_in_every_ayah",
  "most_frequent_letter",
  "harakat_count",
  "harakat_missing",
  "harakat_in_every_ayah",
] as const;
type Row = Record<string, string | number | null>;
type Texts<K extends string> = Record<K, string | null>;

type Details =
  | { word: Row & Texts<"meaning" | "qiraat" | "qiraat_note" | "sarf" | "irab" | "rasm"> }
  | {
      words: (Texts<"sarf" | "irab" | "qiraat"> & { text: string })[];
      ayah: Texts<"irab" | "nozool" | "tajweed_notes"> | null;
    }
  | {
      surah: Row &
        Texts<
          "names" | "revelation" | "goals" | "virtues" | "ayah_count_dani" | "ayah_count_jabari"
        >;
    }
  | { benefits: string[] };

function Statistics({ data, keys }: { data: Row; keys: typeof wordStats | typeof surahStats }) {
  const t = useTranslations("Study");
  return (
    <dl className="divide-y">
      {keys.map((key) => {
        const raw = data[key];
        const value =
          typeof raw === "number"
            ? formatNumber(raw)
            : localDigits(present(raw).replaceAll("/", "، "));
        return (
          value && (
            <div className="flex flex-wrap justify-between gap-2 py-3" key={key}>
              <dt className="text-muted-foreground">{t(key)}</dt>
              {/* A long value goes under its label, and stays at the left. */}
              <dd className="ms-auto text-end font-medium">{value}</dd>
            </div>
          )
        );
      })}
    </dl>
  );
}

interface PanelProps {
  page: ReaderPage;
  ayah: Ayah;
  word: Word;
  segment: Segment;
  tafsir: Tafsir;
  onManage: () => void;
  /** The tabs chosen so far, which outlive the panel (tabs.ts). */
  choices: StudyChoices;
  onChoices: (choices: StudyChoices) => void;
  /** The end of the segment a swipe came in by, until [onEntered] says that its tab is there and chosen. */
  edge?: Edge;
  onEntered: () => void;
  /** Told the tabs on screen, for the swipe between them; `undefined` while the segment is read. */
  shown: RefObject<{ labels: string[]; selected?: string } | undefined>;
}

function buildTabs(
  { page, ayah, tafsir, onManage, choices, onChoices }: PanelProps,
  data: Details,
  t: ReturnType<typeof useTranslations<"Study">>,
) {
  const tabs = new Map<string, ReactNode>();
  function text(label: string, value: string | null | undefined) {
    const body = present(value);
    if (body) tabs.set(label, <Commentary text={body} />);
  }
  function byWord(
    words: Extract<Details, { words: unknown }>["words"],
    key: "qiraat" | "irab" | "sarf",
    label: string,
  ) {
    const entries = words.flatMap((row, i) => {
      const value = present(row[key]);
      if (!value || (key === "qiraat" && !/@[^/@\n]+\//.test(value))) return [];
      const wordKey = ayah.key * 1000 + i + 1;
      return (
        <section key={wordKey} className="border-b py-2 last:border-none">
          <h4 className="quran-font text-2xl text-primary">{row.text}</h4>
          <Commentary text={key === "qiraat" ? readings(value) : value} />
        </section>
      );
    });
    if (entries.length) tabs.set(label, entries);
  }
  if ("word" in data) {
    const { word } = data;
    text(t("meaning"), word.meaning);
    const qiraat = readings(present(word.qiraat));
    const note = present(word.qiraat_note);
    text(t("qiraat"), note ? `${qiraat}\n*${t("qiraat_note")}*\n${note}` : qiraat);
    for (const key of ["sarf", "irab", "rasm"] as const) text(t(key), word[key]);
    if (wordStats.some((key) => word[key] != null))
      tabs.set(t("stats"), <Statistics keys={wordStats} data={word} />);
  } else if ("words" in data) {
    const props = { page, ayah, tafsir, onManage };
    tabs.set(t("mukhtasar"), <Library {...props} mukhtasar />);
    tabs.set(
      t("tafsir"),
      <Library
        {...props}
        otherBooks
        chosen={choices.book}
        onChoose={(book) => onChoices({ ...choices, book })}
      />,
    );
    text(t("tajweed_notes"), data.ayah?.tajweed_notes);
    byWord(data.words, "qiraat", t("qiraat"));
    byWord(data.words, "sarf", t("sarf"));
    byWord(data.words, "irab", t("irabWords"));
    text(t("irabAyah"), data.ayah?.irab);
    text(t("nozool"), data.ayah?.nozool);
  } else if ("benefits" in data) {
    text(t("benefits"), data.benefits.map((line) => `• ${line}`).join("\n"));
  } else {
    const { surah } = data;
    for (const key of ["names", "revelation", "goals", "virtues"] as const)
      text(t(key), surah[key]);
    const counts = (["ayah_count_dani", "ayah_count_jabari"] as const).flatMap((key) => {
      const value = present(surah[key]);
      return value ? [`*${t(key)}*\n${value}`] : [];
    });
    text(t("ayahCount"), counts.join("\n\n"));
    tabs.set(t("stats"), <Statistics keys={surahStats} data={surah} />);
  }
  return tabs;
}

export function Panel(props: PanelProps) {
  const { word, ayah, page, segment, choices, onChoices, edge, onEntered, shown } = props;
  const t = useTranslations("Study");
  const [response, setResponse] = useState<{ key: string; data: Details | null }>();
  const id = { word: word.key, ayah: ayah.key, page: page.page, surah: ayah.surah }[segment];
  const key = `study/${segment}/${id}`;
  const ready = response?.key === key;
  useEffect(() => {
    if (ready) return;
    const controller = new AbortController();
    const { signal } = controller;
    readData<Details>(key, signal).then(
      (data) => {
        if (!signal.aborted) setResponse({ key, data });
      },
      () => {
        if (!signal.aborted) setResponse({ key, data: null });
      },
    );
    return () => controller.abort();
  }, [key, ready]);
  const tabs = ready && response.data ? buildTabs(props, response.data, t) : undefined;
  // The step to the next word is a request of its own, which most often finds that word on this page (index.tsx).
  const next =
    segment === "word" &&
    tabs &&
    page.words[page.words.findIndex(({ key }) => key === word.key) + 1];
  useReadAhead(next ? [`study/word/${next.key}`] : []);
  const labels = [...(tabs?.keys() ?? [])];
  const selected = shownTab(labels, choices.tabs[segment], edge);
  useEffect(() => {
    shown.current = ready ? { labels, selected } : undefined;
    if (!edge || !selected) return;
    onChoices({ ...choices, tabs: { ...choices.tabs, [segment]: selected } });
    onEntered();
  });
  if (!ready)
    return (
      <p role="status" className="text-center text-muted-foreground">
        {t("loading")}
      </p>
    );
  if (!tabs) return <Retry onRetry={() => setResponse(undefined)} />;
  if (!selected) return <p>{t("unavailable")}</p>;
  return (
    <>
      <ChoiceGroup
        className="mb-3 flex gap-3 overflow-x-auto border-b p-1 pb-0"
        aria-label={t(segment)}
        value={selected}
        onChange={(label) => onChoices({ ...choices, tabs: { ...choices.tabs, [segment]: label } })}
      >
        {labels.map((label) => (
          <Toggle
            key={label}
            ref={label === selected ? showChip : undefined}
            value={label}
            className="min-h-11 shrink-0 border-b-2 border-transparent px-2 text-sm font-medium text-muted-foreground aria-pressed:border-primary aria-pressed:text-primary"
          >
            {label}
          </Toggle>
        ))}
      </ChoiceGroup>
      <div className="settles" key={selected}>
        {tabs.get(selected)}
      </div>
    </>
  );
}
