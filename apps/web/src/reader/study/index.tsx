import { ChevronLeft, ChevronRight, Square, Volume2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import { readData } from "../data";
import type { useLibrary } from "../navigation/library";
import { Sheet } from "../sheet";
import type { Ayah, Catalog, ReaderPage, Word } from "../types";
import type { Tafsir } from "./choices";
import { ayahReference, Library } from "./library";
import { Manager } from "./manager";
import { Panel } from "./panel";
import { type Segment, type StudyChoices, segments } from "./tabs";

export { TafsirPage } from "./library";
export { TafsirPicker } from "./picker";

/** A word's own recording. [onPlay] runs first, so the reader's recitation does not talk over it. */
function AudioButton({ word, onPlay }: { word: Word; onPlay?: () => void }) {
  const t = useTranslations("Study");
  const [playing, setPlaying] = useState(false);
  const [failed, setFailed] = useState(false);
  const player = useRef<HTMLAudioElement>(null);
  const file = [word.surah, word.ayah, word.word].map((n) => String(n).padStart(3, "0")).join("");
  async function toggle() {
    // Create the audio only on demand. Its transcript is the word beside this button.
    const audio =
      player.current ??
      new Audio(`https://resources.surahpedia.com/Word_by-Word/${word.surah}/${file}.mp3`);
    player.current = audio;
    audio.onplaying = () => setPlaying(true);
    audio.onpause = audio.onended = () => setPlaying(false);
    audio.onerror = () => {
      setFailed(true);
      setPlaying(false);
      player.current = null;
    };
    if (playing) audio.pause();
    else {
      setFailed(false);
      onPlay?.();
      try {
        audio.currentTime = 0;
        await audio.play();
      } catch {
        setFailed(true);
      }
    }
  }
  useEffect(() => () => player.current?.pause(), []);
  return (
    <>
      <button
        type="button"
        className="icon-btn shrink-0"
        aria-label={t(playing ? "stop" : "play")}
        onClick={toggle}
      >
        {playing ? <Square size={18} /> : <Volume2 size={20} />}
      </button>
      {failed && (
        <span role="alert" className="text-xs text-destructive">
          {t("audioFailed")}
        </span>
      )}
    </>
  );
}

interface Props {
  catalog: Catalog;
  page: ReaderPage;
  ayah: Ayah;
  word?: Word;
  onClose: () => void;
  tafsir: Tafsir;
  /** Runs before a word's recording plays: the reader pauses its recitation. */
  onWordAudio?: () => void;
  /** The reader's marks, which the tafsirs carry too. */
  library?: ReturnType<typeof useLibrary>;
  /** The tafsir to open on: the one a mark in the index names. */
  book?: number;
  /** The word panel's tabs, which the reader keeps from one panel to the next (tabs.ts). */
  choices: StudyChoices;
  onChoices: (choices: StudyChoices) => void;
}

export function StudySheet({
  catalog,
  page,
  ayah,
  word,
  onClose,
  tafsir,
  onWordAudio,
  library,
  book,
  choices,
  onChoices,
}: Props) {
  const t = useTranslations("Study");
  const [manager, setManager] = useState(false);
  const onManage = () => setManager(true);
  return (
    <>
      {word ? (
        <StudyPanel
          catalog={catalog}
          initial={{ page, ayah, word }}
          onClose={onClose}
          onManage={onManage}
          tafsir={tafsir}
          onWordAudio={onWordAudio}
          choices={choices}
          onChoices={onChoices}
        />
      ) : (
        <Sheet title={t("title", { reference: ayahReference(catalog, ayah) })} onClose={onClose}>
          <div className="p-4">
            <p className="quran-font mb-4 rounded-2xl bg-card p-4 text-2xl leading-[2]">
              {ayah.text}
            </p>
            <Library
              page={page}
              ayah={ayah}
              tafsir={tafsir}
              onManage={onManage}
              library={library}
              catalog={catalog}
              initialBook={book}
            />
          </div>
        </Sheet>
      )}
      {manager && <Manager catalog={catalog} tafsir={tafsir} onClose={() => setManager(false)} />}
    </>
  );
}

interface Focus {
  page: ReaderPage;
  ayah: Ayah;
  word: Word;
}

function StudyPanel({
  catalog,
  initial,
  onClose,
  onManage,
  tafsir,
  onWordAudio,
  choices,
  onChoices,
}: {
  catalog: Catalog;
  initial: Focus;
  onClose: () => void;
  onManage: () => void;
  tafsir: Tafsir;
  onWordAudio?: () => void;
  choices: StudyChoices;
  onChoices: (choices: StudyChoices) => void;
}) {
  const t = useTranslations("Study");
  const [focus, setFocus] = useState(initial);
  const [segment, setSegment] = useState<Segment>("word");
  const [busy, setBusy] = useState(false);
  const [failed, setFailed] = useState(false);
  const { page, ayah, word } = focus;
  const reference = ayahReference(catalog, ayah);
  const surah = catalog.surahs[ayah.surah - 1];
  const title =
    segment === "page"
      ? t("pageTitle", { number: formatNumber(page.page) })
      : segment === "surah"
        ? t("surahTitle", { name: surah?.name ?? "" })
        : reference;

  // Try within the current page before loading the neighboring page. At a
  // surah boundary the first word can still be on the page already open.
  function destination(step: number) {
    if (segment === "surah") return catalog.surahs[ayah.surah - 1 + step]?.page;
    const units = segment === "ayah" ? page.ayahs : page.words;
    const i = units.findIndex((unit) => unit.key === (segment === "ayah" ? ayah.key : word.key));
    if (segment !== "page" && units[i + step]) return page.page;
    const target = page.page + step;
    return target >= 1 && target <= 604 ? target : undefined;
  }
  async function move(step: number) {
    const target = destination(step);
    if (!target || busy) return;
    setBusy(true);
    setFailed(false);
    try {
      const next = target === page.page ? page : await readData<ReaderPage>(`page/${target}`);
      const at = step === 1 ? 0 : -1;
      let nextWord: Word | undefined;
      if (segment === "page") nextWord = next.words[0];
      else if (segment === "surah")
        nextWord = next.words.find((item) => item.surah === ayah.surah + step);
      else if (segment === "word")
        nextWord =
          next === page
            ? page.words[page.words.findIndex((w) => w.key === word.key) + step]
            : next.words.at(at);
      else {
        const nextAyah =
          next === page
            ? page.ayahs[page.ayahs.findIndex((a) => a.key === ayah.key) + step]
            : next.ayahs.at(at);
        nextWord = next.words.find((w) => Math.floor(w.key / 1000) === nextAyah?.key);
      }
      const key = nextWord && Math.floor(nextWord.key / 1000);
      const nextAyah = next.ayahs.find((a) => a.key === key);
      if (nextWord && nextAyah) setFocus({ page: next, word: nextWord, ayah: nextAyah });
      else setFailed(true);
    } catch {
      setFailed(true);
    } finally {
      setBusy(false);
    }
  }
  return (
    <Sheet title={title} onClose={onClose}>
      <div className="p-4">
        <div className="flex items-center gap-0.5 rounded-full bg-secondary p-1">
          {segments.map((item) => (
            <button
              type="button"
              key={item}
              className="min-h-10 flex-1 rounded-full px-1 text-xs font-medium whitespace-nowrap aria-pressed:bg-primary aria-pressed:text-primary-foreground sm:text-sm"
              aria-pressed={segment === item}
              disabled={busy}
              onClick={() => setSegment(item)}
            >
              {t(item)}
            </button>
          ))}
        </div>
        <div className="my-3 flex items-center justify-between gap-1">
          <button
            className="icon-btn shrink-0"
            type="button"
            disabled={!destination(-1) || busy}
            onClick={() => move(-1)}
            aria-label={t("previous")}
          >
            <ChevronLeft className="rtl:rotate-180" size={20} />
          </button>
          {segment === "word" ? (
            <div className="flex flex-wrap items-center justify-center gap-1">
              <span className="quran-font text-3xl text-primary">{word.text}</span>
              <AudioButton key={word.key} word={word} onPlay={onWordAudio} />
            </div>
          ) : (
            <span className="text-sm text-muted-foreground">{title}</span>
          )}
          <button
            className="icon-btn shrink-0"
            type="button"
            disabled={!destination(1) || busy}
            onClick={() => move(1)}
            aria-label={t("next")}
          >
            <ChevronRight className="rtl:rotate-180" size={20} />
          </button>
        </div>
        {failed && (
          <p role="alert" className="text-destructive">
            {t("failed")}
          </p>
        )}
        {segment === "ayah" && <p className="quran-font mb-3 text-2xl leading-[2]">{ayah.text}</p>}
        <Panel
          page={page}
          ayah={ayah}
          word={word}
          segment={segment}
          tafsir={tafsir}
          onManage={onManage}
          choices={choices}
          onChoices={onChoices}
        />
      </div>
    </Sheet>
  );
}
