import { useEffect, useSyncExternalStore } from "react";
import { ensureOfflineReader, hasOfflineReader, watchOfflineReader } from "../offline";
import { createStore } from "../store";
import type { Catalog } from "../types";
import {
  downloadAudio,
  downloadedReciters,
  removeAudio,
  savedCount,
  storageRoom,
  totalAyahs,
} from "./audio";
import { listReciters } from "./reciters";

/**
 * The downloads of every reciter, for «التلاوات المحفوظة» and the notes of «القارئ والسرعة». They live outside any
 * sheet, so closing one or returning to the page does not cancel them.
 */
export interface Transfer {
  /** Ayahs on the device, whatever the reciter's kind. */
  count: number;
  /**
   * The reader itself opens offline too (offline.tsx): a complete download without it is finished by «استكمال
   * التنزيل», which only prepares the reader.
   */
  ready?: boolean;
  stage: "idle" | "saving" | "preparing" | "failed" | "full" | "unsupported" | "removing";
  controller?: AbortController;
  /** For `full`: bytes the download still needs, and those the browser has left. */
  needed?: number;
  room?: number;
}

const jobs = createStore<Record<string, Transfer>>({});
let counted: Promise<void> | undefined;

/**
 * Counts each reciter's own transitions (a download, its progress, a removal, a count). A recount that finds another
 * transition made while it read the device is stale and dropped; `recheckReady`, which only says again whether the
 * reader opens offline, is not a transition and never voids one under way.
 */
const generations = new Map<string, number>();

function update(reader: string, transfer: Transfer) {
  generations.set(reader, (generations.get(reader) ?? 0) + 1);
  jobs.update({ ...jobs.snapshot(), [reader]: transfer });
}

async function refresh(reader: string, catalog: Catalog, stage: Transfer["stage"] = "idle") {
  const before = generations.get(reader);
  try {
    const count = await savedCount(reader, catalog);
    const ready = count >= totalAyahs(catalog) && (await hasOfflineReader().catch(() => false));
    if (generations.get(reader) === before) update(reader, { count, stage, ready });
  } catch {
    // Stale too when it fails: a download started meanwhile keeps its progress and its «إلغاء».
    if (generations.get(reader) === before) update(reader, { count: 0, stage: "unsupported" });
  }
}

/**
 * Says again which complete downloads play offline, after the reader's own download finished or was removed: a
 * reciter is never offered as offline when the reader itself would not open.
 */
async function recheckReady(catalog: Catalog) {
  const ready = await hasOfflineReader().catch(() => false);
  const all = jobs.snapshot();
  const next = { ...all };
  let changed = false;
  for (const [id, job] of Object.entries(all)) {
    const value = ready && job.count >= totalAyahs(catalog);
    if (Boolean(job.ready) === value) continue;
    next[id] = { ...job, ready: value };
    changed = true;
  }
  if (changed) jobs.update(next);
}

/** Counts every reciter once: those without a cache of their own have nothing yet. */
function countAll(catalog: Catalog) {
  counted ??= (async () => {
    watchOfflineReader(() => void recheckReady(catalog));
    let present: Set<string>;
    try {
      present = new Set(await downloadedReciters());
    } catch {
      const unsupported: Record<string, Transfer> = {};
      for (const { id } of listReciters()) unsupported[id] = { count: 0, stage: "unsupported" };
      jobs.update(unsupported);
      return;
    }
    const counts: Record<string, Transfer> = {};
    for (const { id } of listReciters()) counts[id] = { count: 0, stage: "idle" };
    jobs.update({ ...counts, ...jobs.snapshot() });
    await Promise.all([...present].map((id) => refresh(id, catalog)));
  })();
  return counted;
}

/** Starts or resumes a download after checking that the browser has room for what is left of it. */
export async function save(reader: string, bytes: number, catalog: Catalog) {
  const current = jobs.snapshot()[reader];
  const done = current?.count ?? 0;
  const total = totalAyahs(catalog);
  const needed = Math.max(0, bytes * (1 - done / total));
  const room = await storageRoom();
  if (room !== undefined && room < needed) {
    update(reader, { count: done, stage: "full", needed, room });
    return;
  }
  // A persistent site is not cleared under storage pressure; the browser may say no, and the download goes on.
  void navigator.storage?.persist?.().catch(() => false);
  const controller = new AbortController();
  const progress = (count: number) => update(reader, { count, stage: "saving", controller });
  progress(done);
  try {
    await downloadAudio(reader, catalog, controller, progress);
    controller.signal.throwIfAborted();
    // «إلغاء» stays: it stops this wait, and the reader's installation unless another download or the settings
    // still want it.
    update(reader, { count: jobs.snapshot()[reader]?.count ?? 0, stage: "preparing", controller });
    await ensureOfflineReader(controller.signal);
    await refresh(reader, catalog);
  } catch (error) {
    await refresh(
      reader,
      catalog,
      error instanceof DOMException && error.name === "AbortError" ? "idle" : "failed",
    );
  }
}

export function cancel(reader: string) {
  jobs.snapshot()[reader]?.controller?.abort();
}

export function remove(reader: string, catalog: Catalog) {
  update(reader, { count: 0, stage: "removing" });
  void removeAudio(reader).then(
    () => refresh(reader, catalog),
    () => refresh(reader, catalog, "failed"),
  );
}

/** Every reciter's download, counted the first time a sheet asks. */
export function useTransfers(catalog: Catalog) {
  const all = useSyncExternalStore(jobs.subscribe, jobs.snapshot, jobs.snapshot);
  useEffect(() => {
    void countAll(catalog);
  }, [catalog]);
  return all;
}

/** What a reciter's row says of its voice: on the device, a download under way, or the network. */
export function voiceSource(transfer: Transfer | undefined, catalog: Catalog) {
  const total = totalAyahs(catalog);
  const count = transfer?.count ?? 0;
  if (transfer?.stage === "saving" || transfer?.stage === "preparing")
    return { kind: "downloading" as const, percent: Math.floor((count * 100) / total) };
  if (count >= total && transfer?.ready) return { kind: "offline" as const };
  return { kind: "streaming" as const };
}
