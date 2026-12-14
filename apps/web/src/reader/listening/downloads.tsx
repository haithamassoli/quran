import { Download, Trash2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { ensureOfflineReader, hasOfflineReader } from "../offline";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import { downloadAudio, removeAudio, savedCount } from "./audio";

interface Transfer {
  count: number;
  stage: "idle" | "saving" | "preparing" | "failed" | "unsupported" | "removing";
  controller?: AbortController;
}

// Keep the queue outside the player so closing the sheet or returning to reading doesn't cancel it.
let jobs: Record<string, Transfer> = {};
const subscribers = new Set<() => void>();
function subscribe(callback: () => void) {
  subscribers.add(callback);
  return () => {
    subscribers.delete(callback);
  };
}
function update(reader: string, transfer: Transfer) {
  jobs = { ...jobs, [reader]: transfer };
  for (const subscriber of subscribers) subscriber();
}

async function refresh(reader: string, stage: Transfer["stage"] = "idle") {
  const before = jobs[reader];
  try {
    const count = await savedCount(reader);
    if (jobs[reader] === before) update(reader, { count, stage });
  } catch {
    update(reader, { count: 0, stage: "unsupported" });
  }
}

async function save(reader: string, catalog: Catalog) {
  const controller = new AbortController();
  const progress = (count: number) => update(reader, { count, stage: "saving", controller });
  progress(jobs[reader]?.count ?? 0);
  try {
    await downloadAudio(reader, catalog, controller, progress);
    controller.signal.throwIfAborted();
    update(reader, { count: jobs[reader]?.count ?? 0, stage: "preparing" });
    await ensureOfflineReader();
    await refresh(reader);
  } catch (error) {
    await refresh(
      reader,
      error instanceof DOMException && error.name === "AbortError" ? "idle" : "failed",
    );
  }
}

function remove(reader: string) {
  update(reader, { count: 0, stage: "removing" });
  void removeAudio(reader).then(
    () => refresh(reader),
    () => refresh(reader, "failed"),
  );
}

export function Downloads({
  reader,
  name,
  catalog,
  onClose,
}: {
  reader: string;
  name: string;
  catalog: Catalog;
  onClose: () => void;
}) {
  const t = useTranslations("Listening");
  const r = useTranslations("Reader");
  const [confirm, setConfirm] = useState(false);
  const [ready, setReady] = useState(false);
  const job = useSyncExternalStore(subscribe, () => jobs[reader]);
  const total = catalog.surahs.reduce((sum, s) => sum + s.count, 0);
  useEffect(() => {
    if (!job) void refresh(reader);
    if (job?.count === total && job.stage === "idle") {
      void hasOfflineReader().then(setReady, () => setReady(false));
    }
  }, [reader, job, total]);
  const done = job?.count === total && job.stage === "idle" && ready;
  const busy = job?.stage === "saving" || job?.stage === "preparing" || job?.stage === "removing";
  return (
    <Sheet title={t("download")} onClose={onClose}>
      <div className="p-5 space-y-4">
        <h3 className="text-lg font-semibold">{name}</h3>
        {!done && <p>{t("downloadInfo")}</p>}
        {job && job.stage !== "unsupported" && (
          <>
            <div role="status">
              {done
                ? t("done")
                : job.stage === "preparing"
                  ? t("preparing")
                  : t("progress", { saved: formatNumber(job.count), total: formatNumber(total) })}
              <progress
                className="block w-full mt-2 accent-primary"
                aria-label={t("download")}
                max={total}
                value={job.count}
              />
            </div>
            {job.stage === "failed" && <p role="alert">{t("failed")}</p>}
            {job.controller && (
              <button type="button" className="pill" onClick={() => job.controller?.abort()}>
                {r("cancel")}
              </button>
            )}
            {!busy &&
              (confirm ? (
                <div className="flex flex-wrap gap-3 items-center">
                  <p>{t("removeQuestion")}</p>
                  <button type="button" className="pill" onClick={() => setConfirm(false)}>
                    {r("cancel")}
                  </button>
                  <button
                    type="button"
                    className="pill text-destructive"
                    onClick={() => {
                      remove(reader);
                      setConfirm(false);
                    }}
                  >
                    {r("remove")}
                  </button>
                </div>
              ) : (
                <div className="flex flex-wrap gap-3">
                  {!done && (
                    <button
                      type="button"
                      className="primary-btn"
                      onClick={() => void save(reader, catalog)}
                    >
                      <Download />
                      {job.count ? t("resume") : t("save", { name })}
                    </button>
                  )}
                  {job.count > 0 && (
                    <button type="button" className="pill" onClick={() => setConfirm(true)}>
                      <Trash2 />
                      {t("remove", { name })}
                    </button>
                  )}
                </div>
              ))}
          </>
        )}
        <p className="text-sm text-muted-foreground">
          {job?.stage === "unsupported" ? t("unsupported") : t("recent")}
        </p>
      </div>
    </Sheet>
  );
}
