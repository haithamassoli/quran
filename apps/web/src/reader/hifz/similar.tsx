import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useState } from "react";
import { formatNumber } from "@/lib/format";
import type { HifzBook, SimilarBook } from "@/lib/quran";
import { readData } from "../data";
import { Retry } from "../pages";
import { placeName } from "../similar/card";
import { keyOf, loadTable } from "../similar/table";
import type { Ayah, Catalog } from "../types";
import type { Request, Similar } from "./model";
import { pairsRequest, useKeptPairs } from "./pairs";
import { Lead, Row, Rows, Section, StrengthIcon } from "./parts";
import type { useHifz } from "./store";
import { useWords } from "./words";

const AYAHS = 6236;
/** Questions of a test started here. */
const ASKED = 5;

/** The table, and the ayahs to begin the rows with; without them the places are named alone. */
function useSources() {
  const [sources, setSources] = useState<{ table: SimilarBook; texts: string[] }>();
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    if (failed || sources) return;
    const controller = new AbortController();
    const rows = readData<Ayah[]>("lookup", controller.signal).catch((): Ayah[] => []);
    Promise.all([loadTable(), rows]).then(
      ([table, rows]) => {
        if (controller.signal.aborted) return;
        setSources({ table, texts: rows.length === AYAHS ? rows.map(({ text }) => text) : [] });
      },
      () => {
        if (!controller.signal.aborted) setFailed(true);
      },
    );
    return () => controller.abort();
  }, [failed, sources]);
  return { sources, failed, retry: () => setFailed(false) };
}

/**
 * What of the record resembles something else in it. Of a whole Quran it takes a phone some tenths of a second, so it
 * is worked out after the screen is drawn; a later answer takes the place of the one on screen.
 */
function useSimilar(book: HifzBook, today: number, kept: string[]) {
  const { sources, ...asked } = useSources();
  const [similar, setSimilar] = useState<Similar>();
  useEffect(() => {
    if (!sources) return;
    const timer = setTimeout(() => {
      setSimilar(JSON.parse(book.similar(sources.table, sources.texts, today, kept)));
    });
    return () => clearTimeout(timer);
  }, [sources, book, today, kept]);
  return { similar, table: sources?.table, ...asked };
}

/** How the passage begins over where it is, or that alone without the ayahs. */
const named = (phrase: string, place: string) =>
  phrase
    ? {
        title: <span className="quran-font block text-xl leading-[1.9]">{phrase}</span>,
        detail: place,
      }
    : { title: place };

/**
 * «متشابهات محفوظي»: the pairs the reader mixes with the day each comes back, then the surahs of what is similar within
 * what they memorized; or one [surah], ayah by ayah. It is one component for both, so that the way back is at once.
 */
export function MySimilar({
  catalog,
  hifz: { book, record, today },
  surah,
  openSurah,
  compare,
  test,
}: {
  catalog: Catalog;
  hifz: ReturnType<typeof useHifz>;
  surah?: number;
  openSurah: (surah: number) => void;
  /** Opens the similar passages of the ayah [key], those with [others] first, or at once its comparison with one. */
  compare: (key: number, others: number[], at?: boolean) => void;
  test: (request: Request) => void;
}) {
  const words = useWords(catalog);
  const { t, n } = words;
  const loading = useTranslations("Study")("loading");
  const kept = useKeptPairs();
  const { similar, table, failed, retry } = useSimilar(book, today, kept);
  if (failed)
    return (
      <div className="py-8 text-center">
        <Retry retry={retry} />
      </div>
    );
  if (!similar || !table)
    return (
      <p role="status" className="p-4">
        {loading}
      </p>
    );
  const { mixing, surahs } = similar;
  if (!mixing.length && !surahs.length)
    return (
      <div className="px-1 py-4">
        <p className="font-medium">{t("noSimilar")}</p>
        <p className="text-sm text-muted-foreground">{t("noSimilarHint")}</p>
      </div>
    );

  let body: ReactNode;
  // Drawn anew for each test.
  let request: (() => Request) | undefined;
  if (surah) {
    request = () => pairsRequest(book.pairsToAsk(table, surah, ASKED, today, kept));
    const { places = [] } = surahs.find((item) => item.surah === surah) ?? {};
    body = (
      <Rows>
        {places.map((item) => {
          const { ayah, others, phrase, state } = item;
          const key = keyOf(ayah);
          const where = others.map((other) => placeName(catalog, keyOf(other))).join("، ");
          return (
            <Row
              // An ayah has a row for each passage in it that resembles others.
              key={`${ayah}-${others.join()}-${phrase}`}
              {...named(phrase, `${t("ayah", { range: formatNumber(key % 1000) })} · ${where}`)}
              end={
                state !== "untested" && (
                  <span
                    role="img"
                    aria-label={t(state === "settled" ? "settled" : "mixing")}
                    className="hifz-state"
                    data-strength={state === "settled" ? "strong" : "fair"}
                  >
                    <StrengthIcon strength={state === "settled" ? "strong" : "fair"} />
                  </span>
                )
              }
              onClick={() => compare(key, others.map(keyOf))}
            />
          );
        })}
      </Rows>
    );
  } else {
    const due = book.duePairs(today, kept);
    request = due.length
      ? () => pairsRequest(due)
      : surahs.length
        ? () => ({ kinds: ["similar"], count: ASKED, firstPage: 1, lastPage: 604 })
        : undefined;
    body = (
      <>
        {mixing.length > 0 && (
          <Section title={t("mixing")}>
            <Rows>
              {mixing.map(({ id, first, second, phrase, days }) => {
                const [a, b] = [keyOf(first), keyOf(second)];
                return (
                  <Row
                    key={id}
                    {...named(phrase, words.pair(a, b))}
                    end={
                      <span className="hifz-when" data-strength={days ? "lost" : "fair"}>
                        {days === 0
                          ? t("today")
                          : days === 1
                            ? t("tomorrow")
                            : t("inDays", n(days))}
                      </span>
                    }
                    onClick={() => compare(a, [b], true)}
                  />
                );
              })}
            </Rows>
          </Section>
        )}
        {surahs.length > 0 && (
          <Section title={t("surahs")}>
            <Rows>
              {surahs.map(({ surah, places }) => (
                <Row
                  key={surah}
                  title={words.surah(surah)}
                  detail={record.plan.quiet ? undefined : t("places", n(places.length))}
                  end={<Lead />}
                  onClick={() => openSurah(surah)}
                />
              ))}
            </Rows>
          </Section>
        )}
      </>
    );
  }
  return (
    <>
      <div className="hifz-long space-y-4 pb-2">{body}</div>
      {request && (
        <div className="hifz-foot">
          <button
            type="button"
            className="primary-btn hifz-main flex-1"
            onClick={() => request && test(request())}
          >
            {t("testYourself")}
          </button>
        </div>
      )}
    </>
  );
}
