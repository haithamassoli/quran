import type { MemorizationPassage } from "@tilawa/core";
import { useTranslations } from "next-intl";
import { useEffect, useRef, useState } from "react";
import { readData } from "../data";
import { Mushaf } from "../mushaf";
import { pageOf } from "../page-of";
import { decodeLines, loadPage, Retry } from "../pages";
import { Sheet } from "../sheet";
import type { Catalog, ReaderPage, Word } from "../types";
import { inPassage, visibility } from "./exercise";
import { Recitation, type Warnings } from "./recitation";
import { usePracticeSettings } from "./settings";

/** The page of the ayah [key], which only an older catalog has to look up (page-of.ts). */
async function placeOf(catalog: Catalog, key: number) {
  const page = await pageOf(catalog, Math.floor(key / 1000), key % 1000);
  if (!page) throw new Error("No page");
  return page;
}

// A guided passage may span pages. Leave the reader's position and the quiz underneath untouched.
export function Guided({
  range,
  catalog,
  close,
}: {
  range: MemorizationPassage;
  catalog: Catalog;
  close: () => void;
}) {
  const t = useTranslations();
  const [passage, setPassage] = useState<{ words: Word[]; pages: ReaderPage[] }>();
  const [page, setPage] = useState<ReaderPage>();
  const [current, setCurrent] = useState<number>();
  const [place, setPlace] = useState<number>();
  const [shown, setShown] = useState(new Set<number>());
  const [warnings, setWarnings] = useState<Warnings>(new Map());
  const [failed, setFailed] = useState(false);
  const [hint, setHint] = useState<number>();
  const hints = useRef<(key: number) => boolean>(() => false);
  const { track, hideGuides, hideNumbers } = usePracticeSettings();
  const heard = place ? Math.floor(place / 1000) : range.surah * 1000 + range.fromAyah;
  useEffect(() => {
    if (!hint) return;
    const id = window.setTimeout(() => setHint(undefined), 2000);
    return () => clearTimeout(id);
  }, [hint]);
  useEffect(() => {
    if (failed) return;
    let active = true;
    // Memorization draws the page from its line images (pages.tsx decodeLines).
    placeOf(catalog, heard)
      .then(loadPage)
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
  }, [heard, catalog, failed]);
  useEffect(() => {
    if (failed || passage) return;
    const controller = new AbortController();
    async function load() {
      const within = inPassage(range);
      const [first, last] = await Promise.all([
        placeOf(catalog, range.surah * 1000 + range.fromAyah),
        placeOf(catalog, range.surah * 1000 + range.toAyah),
      ]);
      const numbers = Array.from({ length: last - first + 1 }, (_, i) => first + i);
      const pages: ReaderPage[] = [];
      // Fetch word boxes without decoding line images for the entire surah.
      for (let i = 0; i < numbers.length; i += 4) {
        const batch = await Promise.all(
          numbers.slice(i, i + 4).map((n) => readData<ReaderPage>(`page/${n}`, controller.signal)),
        );
        pages.push(...batch);
      }
      const words = pages.flatMap((page) => page.words.filter(within));
      if (!words.length) throw new Error("Missing passage");
      if (!controller.signal.aborted) setPassage({ words, pages });
    }
    void load().catch(() => {
      if (!controller.signal.aborted) setFailed(true);
    });
    return () => controller.abort();
  }, [failed, passage, catalog, range]);
  if (failed || !passage || !page)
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
  const { words, pages } = passage;
  return (
    <Recitation
      words={words}
      pages={pages}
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
            mistake: warnings.get(key),
          })}
        />
      </div>
    </Recitation>
  );
}
