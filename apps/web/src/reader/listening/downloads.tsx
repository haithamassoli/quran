import { Download, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useMemo, useState } from "react";
import { formatNumber } from "@/lib/format";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import { ReciterSearch } from "./reciter-sheet";
import { type ReciterInfo, recitationSize, searchReciters } from "./reciters";
import { cancel, remove, save, type Transfer, useTransfers } from "./saved";
import "./reciter-sheet.css";

/**
 * «التلاوات المحفوظة» (native ListeningDownloads.kt): every reciter can be downloaded whole into Cache Storage, all
 * 6,236 ayah clips or the 114 surah files with their timings, counted in ayahs either way. A download can be stopped
 * and resumed, even after the browser restarts, and removing one asks first. The 100 recent clips are kept apart.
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
  /** Kept for the listening screen, which passes the chosen reciter's name; each row shows its own. */
  name?: string;
  catalog: Catalog;
  onClose: () => void;
}) {
  const t = useTranslations("Audio");
  const [query, setQuery] = useState("");
  const transfers = useTransfers(catalog);
  const known = Object.keys(transfers).length > 0;
  // Ordered when the counts arrive and on each search, not on each ayah a download adds.
  // biome-ignore lint/correctness/useExhaustiveDependencies: transfers change with every ayah saved; see above.
  const order = useMemo(() => {
    const rank = (id: string) => {
      const job = transfers[id];
      if (id === reader) return 0;
      return job && (job.count > 0 || job.stage === "saving") ? 1 : 2;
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
            <ReciterSearch query={query} onQuery={setQuery} />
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
                />
              ))}
            </ul>
          </>
        )}
      </div>
    </Sheet>
  );
}

function DownloadRow({
  reciter,
  job,
  catalog,
}: {
  reciter: ReciterInfo;
  job: Transfer | undefined;
  catalog: Catalog;
}) {
  const t = useTranslations("Audio");
  const [confirm, setConfirm] = useState(false);
  const total = catalog.surahs.reduce((sum, s) => sum + s.count, 0);
  const count = job?.count ?? 0;
  const complete = count >= total && Boolean(job?.ready);
  const running = job?.stage === "saving" || job?.stage === "preparing";
  const busy = running || job?.stage === "removing";
  const size = (bytes: number, short = false) => {
    const { amount, gigabytes } = recitationSize(bytes);
    const key = short ? (gigabytes ? "gb" : "mb") : gigabytes ? "sizeGb" : "sizeMb";
    return t(key, { amount: formatNumber(amount) });
  };
  const percent = Math.floor((count * 100) / total);
  return (
    <li className="download-row display-row">
      <span className="font-medium">{reciter.name}</span>
      {job?.stage === "failed" && (
        <p role="alert" className="text-sm text-destructive">
          {t("failed")}
        </p>
      )}
      {job?.stage === "full" && (
        <p role="alert" className="text-sm text-destructive">
          {t("full", { needed: size(job.needed ?? 0, true), room: size(job.room ?? 0, true) })}
        </p>
      )}
      {complete && !busy ? (
        <span className="text-sm text-primary">{t("offline")}</span>
      ) : count === 0 && !running ? (
        <span className="text-sm text-muted-foreground">{size(reciter.bytes)}</span>
      ) : (
        <div role="status" className="grid gap-1 text-sm">
          <progress aria-label={reciter.name} max={total} value={count} />
          <span className="flex flex-wrap justify-between gap-x-3">
            <span>
              {job?.stage === "preparing"
                ? t("preparing")
                : t("progress", { saved: formatNumber(count), total: formatNumber(total) })}
            </span>
            {running && (
              <span className="text-primary">
                {t("percent", { percent: formatNumber(percent) })}
              </span>
            )}
          </span>
        </div>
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
              remove(reciter.id, catalog);
            }}
          >
            {t("remove")}
          </button>
        </div>
      ) : (
        <div className="flex flex-wrap gap-2">
          {running ? (
            <button type="button" className="pill" onClick={() => cancel(reciter.id)}>
              {t("cancel")}
            </button>
          ) : (
            !busy && (
              <>
                {!complete && (
                  <button
                    type="button"
                    className="pill"
                    aria-label={count ? undefined : t("downloadName", { name: reciter.name })}
                    onClick={() => void save(reciter.id, reciter.bytes, catalog)}
                  >
                    <Download />
                    {count ? t("resume") : t("download")}
                  </button>
                )}
                {count > 0 && (
                  <button
                    type="button"
                    className="pill text-destructive"
                    aria-label={t("removeName", { name: reciter.name })}
                    onClick={() => setConfirm(true)}
                  >
                    <Trash2 />
                    {t("remove")}
                  </button>
                )}
              </>
            )
          )}
        </div>
      )}
    </li>
  );
}
