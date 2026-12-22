import type { MemorizationPassage } from "@tilawa/core";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { readData } from "../data";
import { Mushaf } from "../mushaf";
import { decodeLines, loadPage, Retry } from "../pages";
import { Sheet } from "../sheet";
import type { Ayah, Catalog, ReaderPage, Word } from "../types";
import { visibility } from "./exercise";
import { Recitation } from "./recitation";
import { usePracticeSettings } from "./settings";

// A guided passage may span pages. Leave the reader's position and the quiz underneath untouched.
export function Guided({
  rows,
  range,
  catalog,
  close,
}: {
  rows: Ayah[];
  range: MemorizationPassage;
  catalog: Catalog;
  close: () => void;
}) {
  const t = useTranslations();
  const [words, setWords] = useState<Word[]>();
  const [page, setPage] = useState<ReaderPage>();
  const [current, setCurrent] = useState<number>();
  const [place, setPlace] = useState<number>();
  const [shown, setShown] = useState(new Set<number>());
  const [warnings, setWarnings] = useState(new Set<number>());
  const [failed, setFailed] = useState(false);
  const [hint, setHint] = useState<number>();
  const hints = useRef<(key: number) => boolean>(() => false);
  const { track, hideGuides, hideNumbers } = usePracticeSettings();
  const target = rows.find(
    (r) => r.key === (place ? Math.floor(place / 1000) : range.surah * 1000 + range.fromAyah),
  )?.page;
  useEffect(() => {
    if (!hint) return;
    const id = window.setTimeout(() => setHint(undefined), 2000);
    return () => clearTimeout(id);
  }, [hint]);
  useEffect(() => {
    if (failed || !target) return;
    let active = true;
    // Memorization draws the page from its line images (pages.tsx decodeLines).
    loadPage(target)
      .then((p) => decodeLines(p).then(() => p))
      .then(
        (p) => {
          if (active) setPage(p);
        },
        () => {
          if (active) setFailed(true);
        },
      );
    return () => {
      active = false;
    };
  }, [target, failed]);
  useEffect(() => {
    if (failed || words) return;
    const controller = new AbortController();
    async function load() {
      const pages = [
        ...new Set(
          rows
            .filter(
              (r) => r.surah === range.surah && r.ayah >= range.fromAyah && r.ayah <= range.toAyah,
            )
            .map((r) => r.page),
        ),
      ];
      const result: Word[] = [];
      // Fetch word boxes without decoding line images for the entire surah.
      for (let i = 0; i < pages.length; i += 4) {
        const batch = await Promise.all(
          pages.slice(i, i + 4).map((n) => readData<ReaderPage>(`page/${n}`, controller.signal)),
        );
        for (const page of batch)
          result.push(
            ...page.words.filter(
              (w) => w.surah === range.surah && w.ayah >= range.fromAyah && w.ayah <= range.toAyah,
            ),
          );
      }
      if (!result.length) throw new Error("Missing passage");
      if (!controller.signal.aborted) setWords(result);
    }
    void load().catch(() => {
      if (!controller.signal.aborted) setFailed(true);
    });
    return () => controller.abort();
  }, [failed, words, rows, range]);
  if (failed || !words || !page)
    return (
      <Sheet title={t("Practice.recite")} onClose={close}>
        {failed ? (
          <Retry retry={() => setFailed(false)} />
        ) : (
          <p role="status" className="p-4">
            {t("Study.loading")}
          </p>
        )}
      </Sheet>
    );
  return (
    <Recitation
      words={words}
      catalog={catalog}
      onClose={close}
      onHints={(capture) => {
        hints.current = capture;
      }}
      onShow={(keys, show) => setShown((prior) => visibility(prior, keys, show))}
      onTint={setCurrent}
      onPlace={setPlace}
      onWarnings={setWarnings}
    >
      <div
        className="practice-stage grid h-[60dvh] place-items-center bg-background"
        onClickCapture={(e) => {
          const key =
            e.target instanceof Element
              ? Number(e.target.closest<HTMLElement>("[data-word]")?.dataset.word)
              : 0;
          if (!key || hint === key || shown.has(key) || !words.some((w) => w.key === key)) return;
          if (!hints.current(key)) return;
          track("peek", key);
          setHint(key);
        }}
      >
        <Mushaf
          page={page}
          catalog={catalog}
          hideGuides={hideGuides}
          hideNumbers={hideNumbers}
          practice={({ key }) => ({
            hidden: !shown.has(key) && key !== hint,
            tint: key === current || key === hint ? "var(--quran-tint)" : undefined,
            mistake: warnings.has(key),
          })}
        />
      </div>
    </Recitation>
  );
}
