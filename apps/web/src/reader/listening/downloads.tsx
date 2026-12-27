import { Download, ListChecks, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useMemo, useState } from "react";
import { counted, formatNumber } from "@/lib/format";
import type { CatalogReciter } from "@/lib/quran";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import { ReciterSearch } from "./reciter-sheet";
import { searchReciters, totalAyahs } from "./reciters";
import {
  ayahsSaved,
  cancel,
  downloadPercent,
  isRunning,
  prepare,
  remove,
  save,
  surahsSaved,
  type Transfer,
  useTransfers,
} from "./saved";
import { useSize } from "./size";
import { SurahPicker } from "./surah-list";
import { ReciterTitle } from "./voice-title";
import "./reciter-sheet.css";

/**
 * «التلاوات المحفوظة» (native ListeningDownloads.kt): every reciter can be downloaded into Cache Storage, whole or the
 * surahs picked in «اختيار سور». A download can be stopped and resumed, even after the browser restarts, and removing
 * one asks first. The 100 recent clips are kept apart.
 *
 * The chosen reciter leads, then those downloaded or downloading, then the rest; the order is fixed while the sheet
 * is open, so a row does not move away from the pointer that started its download.
 */
export function Downloads({
  reader,
  catalog,
  onClose,
}: {
  /** The reciter chosen in the player. */
  reader: string;
  catalog: Catalog;
  onClose: () => void;
}) {
  const t = useTranslations("Audio");
  const [query, setQuery] = useState("");
  const transfers = useTransfers(catalog);
  const known = Object.keys(transfers).length > 0;
  const [picking, setPicking] = useState<CatalogReciter>();
  // Ordered when the counts arrive and on each search, not on each ayah a download adds.
  // biome-ignore lint/correctness/useExhaustiveDependencies: transfers change with every ayah saved; see above.
  const order = useMemo(() => {
    const rank = (id: string) => {
      const job = transfers[id];
      if (id === reader) return 0;
      return job && (job.saved.size > 0 || job.stage === "saving") ? 1 : 2;
    };
    return searchReciters(query).sort((a, b) => rank(a.id) - rank(b.id));
  }, [query, reader, known]);
  const unsupported = Object.values(transfers).some((job) => job.stage === "unsupported");
  return (
    <Sheet title={t("downloads")} onClose={onClose}>
      <div className="grid gap-3 p-4">
        <p>{t("downloadHint")}</p>
        {unsupported ? (
          <p role="alert">{t("unsupported")}</p>
        ) : (
          <>
            <ReciterSearch
              query={query}
              onQuery={setQuery}
              label={t("search")}
              hint={t("searchHint")}
            />
            {!order.length && (
              <p role="status" className="py-4 text-center text-muted-foreground">
                {t("none")}
              </p>
            )}
            <ul className="grid gap-0.5">
              {order.map((reciter) => (
                <DownloadRow
                  key={reciter.id}
                  reciter={reciter}
                  job={transfers[reciter.id]}
                  catalog={catalog}
                  onPick={() => setPicking(reciter)}
                />
              ))}
            </ul>
          </>
        )}
      </div>
      {picking && (
        <SurahPicker
          reciter={picking}
          catalog={catalog}
          onBack={() => setPicking(undefined)}
          onClose={onClose}
        />
      )}
    </Sheet>
  );
}

function DownloadRow({
  reciter,
  job,
  catalog,
  onPick,
}: {
  reciter: CatalogReciter;
  job: Transfer | undefined;
  catalog: Catalog;
  onPick: () => void;
}) {
  const t = useTranslations("Audio");
  const [confirm, setConfirm] = useState(false);
  const total = totalAyahs(reciter.id, catalog);
  const count = ayahsSaved(job);
  const surahs = surahsSaved(job, catalog);
  const whole = count >= total;
  const running = isRunning(job);
  const busy = running || job?.stage === "removing";
  const size = useSize();
  const percent = job ? downloadPercent(reciter.id, job, catalog) : 0;
  // The surahs are what the reader picks, so they are what is counted; a first surah stopped midway has only ayahs.
  const note = () => {
    if (whole && job?.ready) return t("offline");
    if (surahs) return t("savedSurahs", counted(surahs));
    if (count) return t("progress", { saved: formatNumber(count), total: formatNumber(total) });
    return size(reciter.bytes);
  };
  return (
    <li className="download-row display-row">
      <ReciterTitle reciter={reciter} />
      {job?.stage === "failed" && (
        <p role="alert" className="text-sm text-destructive">
          {t("failed")}
        </p>
      )}
      {job?.removalFailed && (
        <p role="alert" className="text-sm text-destructive">
          {t("removeFailed")}
        </p>
      )}
      {job?.stage === "full" && (
        <p role="alert" className="text-sm text-destructive">
          {t("full", { needed: size(job.needed ?? 0, true), room: size(job.room ?? 0, true) })}
        </p>
      )}
      {running ? (
        <div role="status" className="grid gap-1 text-primary text-sm">
          <span>
            {job?.stage === "preparing"
              ? t("preparing")
              : t("downloading", { percent: formatNumber(percent) })}
          </span>
          <progress aria-label={reciter.name} max={100} value={percent} />
        </div>
      ) : (
        <span className={`text-sm ${count ? "text-primary" : "text-muted-foreground"}`}>
          {note()}
        </span>
      )}
      {confirm ? (
        <div className="flex flex-wrap items-center gap-2">
          <p className="flex-1">{t("removeConfirm", { name: reciter.name })}</p>
          <button type="button" className="pill" onClick={() => setConfirm(false)}>
            {t("keep")}
          </button>
          <button
            type="button"
            className="pill text-destructive"
            onClick={() => {
              setConfirm(false);
              void remove(reciter.id, catalog);
            }}
          >
            {t("remove")}
          </button>
        </div>
      ) : (
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            className="pill download-pick"
            aria-label={t("pickSurahsName", { name: reciter.name })}
            onClick={onPick}
          >
            <ListChecks />
            {t("pickSurahs")}
          </button>
          {running && (
            <button type="button" className="pill" onClick={() => void cancel(reciter.id, catalog)}>
              {t("cancel")}
            </button>
          )}
          {!busy && !whole && (
            <button
              type="button"
              className="pill"
              aria-label={count ? undefined : t("downloadName", { name: reciter.name })}
              onClick={() => void save(reciter.id, reciter.bytes, catalog)}
            >
              <Download />
              {count ? t("downloadRest") : t("download")}
            </button>
          )}
          {!busy && surahs > 0 && !job?.ready && (
            <button
              type="button"
              className="pill"
              onClick={() => void prepare(reciter.id, reciter.bytes, catalog)}
            >
              {t("prepare")}
            </button>
          )}
          {!busy && count > 0 && (
            <button
              type="button"
              className="icon-btn ms-auto text-destructive"
              aria-label={t("removeName", { name: reciter.name })}
              title={t("removeName", { name: reciter.name })}
              onClick={() => setConfirm(true)}
            >
              <Trash2 />
            </button>
          )}
        </div>
      )}
    </li>
  );
}
