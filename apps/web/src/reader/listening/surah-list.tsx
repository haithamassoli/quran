/**
 * «قائمة السور» opens «السور» (native `listening/ListeningSurahs.kt`): every surah, opened at the one being recited,
 * with where each would start again. A name or a number finds one as the reader's search does, whatever the hamza,
 * the tashkeel or the digits typed (`searchSurahNumbers` of shared/core).
 *
 * Each row says «مكية · ١١٠ آيات», «توقّفت عند الآية ٢٣» for a surah left midway, or «تُتلى الآن · الآية ١٠» with
 * three moving bars on the one heard. Choosing a row is the caller's: it plays the surah, except the one being heard,
 * which only closes the list. The button at the end of a row downloads that surah in the voice chosen, named above the
 * list (surah-download.tsx).
 *
 * `SurahPicker` is the same list for any reciter of «التلاوات المحفوظة», without changing the one being heard: nothing
 * plays from it, so the whole row is the download's button.
 */
import { Search, X } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type ReactNode,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { formatNumber } from "@/lib/format";
import { type CatalogReciter, searchSurahNumbers } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { recall } from "../settings";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import type { Player } from "./player";
import { findReciter } from "./reciters";
import {
  cancelSurah,
  removeSurah,
  type SurahDownload,
  saveSurah,
  surahDownload,
  type Transfer,
  useTransfers,
} from "./saved";
import { useSize } from "./size";
import { SurahDownloadButton, SurahMark, useDownloadNote } from "./surah-download";

/** Rows above the current surah left in view, so it is not pinned to the top edge. */
const contextRows = 2;

/** Where [surah] would start again: the player keeps each surah's ayah as `listening-ayah-<surah>`. */
function rememberedAyah(surah: number) {
  const saved = Number(recall(`listening-ayah-${surah}`));
  return Number.isInteger(saved) && saved > 1 ? saved : 1;
}

/** Three bars that rise and fall while the voice is heard; with reduced motion they stand at uneven heights. */
function Equalizer() {
  return (
    <span className="listen-equalizer" aria-hidden="true">
      <span className="listen-bar" />
      <span className="listen-bar" />
      <span className="listen-bar" />
    </span>
  );
}

/** «مكية · ١١٠ آيات». */
function useSurahDetails(catalog: Catalog) {
  const t = useTranslations("Surah");
  return (surah: number) => {
    const info = catalog.surahs[surah - 1];
    const count = info?.count ?? 0;
    return `${t(info?.place ? "revelation.madinah" : "revelation.makkah")} · ${t("ayahs", { count, formatted: formatNumber(count) })}`;
  };
}

export function SurahList({
  catalog,
  player,
  onChoose,
  onClose,
}: {
  catalog: Catalog;
  player: Player;
  onChoose: (surah: number) => void;
  onClose: () => void;
}) {
  const t = useTranslations("ListeningUi");
  const details = useSurahDetails(catalog);
  const {
    surah: current,
    ayah,
    phase,
    reader,
  } = useSyncExternalStore(player.subscribe, player.snapshot);
  const playing = phase === "playing";
  // Only the recitation moving on to another surah changes these while the list is open: the surah it finished is
  // no longer left part way.
  // biome-ignore lint/correctness/useExhaustiveDependencies: read again when the recitation reaches another surah.
  const remembered = useMemo(
    () => new Map(catalog.surahs.map((s) => [s.surah, rememberedAyah(s.surah)])),
    [catalog, current],
  );
  const note = (surah: number): Note => {
    if (surah === current && playing)
      return { text: t("now", { ayah: formatNumber(ayah) }), tone: "accent" };
    const at = surah === current ? ayah : (remembered.get(surah) ?? 1);
    if (at > 1) return { text: t("stoppedAt", { ayah: formatNumber(at) }), tone: "accent" };
    return { text: details(surah) };
  };
  return (
    <Sheet title={t("surahsTitle")} onClose={onClose} size="full">
      <DownloadableSurahs reciter={findReciter(reader)} catalog={catalog} first={current}>
        {({ surah, download, press, asking }) => {
          const chosen = surah === current;
          return (
            <>
              <button
                type="button"
                className="listen-row"
                aria-current={chosen || undefined}
                onClick={() => onChoose(surah)}
              >
                <SurahText catalog={catalog} surah={surah} download={download} note={note(surah)} />
                {chosen && playing && <Equalizer />}
              </button>
              <SurahDownloadButton
                name={catalog.surahs[surah - 1]?.name ?? ""}
                download={download}
                asking={asking}
                onPress={press}
              />
            </>
          );
        }}
      </DownloadableSurahs>
    </Sheet>
  );
}

/** «اختيار سور»: the surahs of one reciter, to download. */
export function SurahPicker({
  reciter,
  catalog,
  onBack,
  onClose,
}: {
  reciter: CatalogReciter;
  catalog: Catalog;
  onBack: () => void;
  onClose: () => void;
}) {
  const t = useTranslations("Audio");
  const details = useSurahDetails(catalog);
  return (
    <Sheet
      title={t("pickSurahs")}
      onClose={onClose}
      size="full"
      back={{ label: t("backToDownloads"), onBack }}
    >
      <DownloadableSurahs reciter={reciter} catalog={catalog} first={1}>
        {({ surah, download, press, asking }) => (
          <button
            type="button"
            className="listen-row"
            aria-expanded={download.kind === "saved" ? asking : undefined}
            onClick={press}
          >
            <SurahText
              catalog={catalog}
              surah={surah}
              download={download}
              note={{ text: details(surah) }}
            />
            <SurahMark name={catalog.surahs[surah - 1]?.name ?? ""} download={download} />
          </button>
        )}
      </DownloadableSurahs>
    </Sheet>
  );
}

/** A line under a surah's name, and its colour when it is not the quiet one. */
interface Note {
  text: string;
  tone?: "accent" | "error";
}

/** The surah's number and name over its own note, unless its download has something to say in its place. */
function SurahText({
  catalog,
  surah,
  download,
  note,
}: {
  catalog: Catalog;
  surah: number;
  download: SurahDownload;
  note: Note;
}) {
  const downloading = useDownloadNote(download);
  const { text, tone } = downloading ?? note;
  return (
    <>
      <span className="listen-tile" aria-hidden="true">
        {formatNumber(surah)}
      </span>
      <span className="min-w-0 flex-1">
        <span className="block font-semibold text-base">{catalog.surahs[surah - 1]?.name}</span>
        <span className="listen-note block text-sm" data-tone={tone}>
          {text}
        </span>
      </span>
    </>
  );
}

/** What a row draws: a surah, its download, and `press`, which starts it, stops it, or asks before deleting it. */
interface Row {
  surah: number;
  download: SurahDownload;
  press: () => void;
  /** The question before the deletion is open under the row. */
  asking: boolean;
}

/** The search and the surahs it finds with [reciter]'s downloads of them, opened at [first]. */
function DownloadableSurahs({
  reciter,
  catalog,
  first,
  children,
}: {
  reciter: CatalogReciter | undefined;
  catalog: Catalog;
  first: number;
  children: (row: Row) => ReactNode;
}) {
  const t = useTranslations("ListeningUi");
  const audio = useTranslations("Audio");
  const job = useTransfers(catalog)[reciter?.id ?? ""];
  const [query, setQuery] = useState("");
  const [removing, setRemoving] = useState<number>();
  const list = useRef<HTMLOListElement>(null);
  const matches = useMemo(() => {
    if (!query.trim()) return catalog.surahs.map((s) => s.surah);
    return searchSurahNumbers(query).filter((n) => catalog.surahs[n - 1]);
  }, [catalog, query]);
  // Opens at the first surah wanted; every letter typed brings the best matches back to the top.
  // biome-ignore lint/correctness/useExhaustiveDependencies: only on opening and on a new query, so that the list never jumps while the reader scrolls it.
  useLayoutEffect(() => {
    // The sheet opens its dialog after this runs: measure once it is laid out.
    const frame = requestAnimationFrame(() => {
      const el = list.current;
      const scroller = el?.closest(".overflow-y-auto");
      if (!el || !scroller) return;
      if (query) {
        scroller.scrollTo({ top: 0 });
        return;
      }
      const row = el.children[Math.max(0, first - 1 - contextRows)];
      if (!row) return;
      const search = scroller.querySelector<HTMLElement>(".listen-search")?.offsetHeight ?? 0;
      scroller.scrollTo({
        top:
          row.getBoundingClientRect().top -
          scroller.getBoundingClientRect().top +
          scroller.scrollTop -
          search,
      });
    });
    return () => cancelAnimationFrame(frame);
  }, [query]);
  const press = (surah: number, download: SurahDownload) => {
    if (!reciter) return;
    if (download.kind === "saved") setRemoving(removing === surah ? undefined : surah);
    else if (download.kind === "missing") void saveSurah(reciter.id, reciter.bytes, catalog, surah);
    else void cancelSurah(reciter.id, reciter.bytes, catalog, surah);
  };
  return (
    <>
      <div className="listen-search">
        {reciter && <p className="listen-by">{audio("byReciter", { name: reciter.name })}</p>}
        <label className="listen-field">
          <Search aria-hidden="true" />
          <input
            type="text"
            className="listen-input"
            dir={typedDirection(query)}
            value={query}
            aria-label={t("search")}
            placeholder={t("searchHint")}
            autoComplete="off"
            onChange={(e) => setQuery(e.target.value)}
          />
          {query && (
            <button
              type="button"
              className="icon-btn plain"
              aria-label={t("searchClear")}
              onClick={() => setQuery("")}
            >
              <X />
            </button>
          )}
        </label>
        <DownloadProblem job={job} />
      </div>
      {matches.length === 0 && (
        <p className="p-6 text-muted-foreground" aria-live="polite">
          {t("none")}
        </p>
      )}
      <ol ref={list} className="listen-surahs" aria-label={t("surahsTitle")}>
        {matches.map((surah) => {
          const download = surahDownload(job, catalog, surah);
          const asking = removing === surah && download.kind === "saved";
          return (
            <li key={surah} className="display-row">
              <div className="listen-item">
                {children({ surah, download, asking, press: () => press(surah, download) })}
              </div>
              {asking && reciter && (
                <div className="listen-question">
                  <p className="flex-1">
                    {audio("surahRemoveConfirm", {
                      name: catalog.surahs[surah - 1]?.name ?? "",
                      reciter: reciter.name,
                    })}
                  </p>
                  <button type="button" className="pill" onClick={() => setRemoving(undefined)}>
                    {audio("keep")}
                  </button>
                  <button
                    type="button"
                    className="pill text-destructive"
                    onClick={() => {
                      setRemoving(undefined);
                      void removeSurah(reciter.id, catalog, surah);
                    }}
                  >
                    {audio("remove")}
                  </button>
                </div>
              )}
            </li>
          );
        })}
      </ol>
    </>
  );
}

/**
 * What no row says: no room left in the browser, no storage at all, or a deletion that failed. A surah that did not
 * download says so itself.
 */
function DownloadProblem({ job }: { job: Transfer | undefined }) {
  const t = useTranslations("Audio");
  const size = useSize();
  if (job?.stage !== "full" && job?.stage !== "unsupported" && !job?.removalFailed) return null;
  return (
    <p role="alert" className="mt-2 text-destructive text-sm">
      {job.stage === "full"
        ? t("full", { needed: size(job.needed ?? 0, true), room: size(job.room ?? 0, true) })
        : t(job.stage === "unsupported" ? "unsupported" : "removeFailed")}
    </p>
  );
}
