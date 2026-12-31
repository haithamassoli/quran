import { useEffect, useSyncExternalStore } from "react";
import { ensureOfflineReader, hasOfflineReader, watchOfflineReader } from "../offline";
import { createStore } from "../store";
import type { Catalog } from "../types";
import {
  downloadedReciters,
  downloadSurah,
  removeAudio,
  removeEmptied,
  removeSurahAudio,
  savedAyahs,
  storageRoom,
  sweepUnfinished,
  unfinishedBytes,
} from "./audio";
import { listReciters, recitedSurahs, totalAyahs } from "./reciters";

/**
 * The downloads of every reciter, for «التلاوات المحفوظة», «السور» and the notes of «القارئ». They live
 * outside any sheet, so closing one or returning to the page does not cancel them.
 *
 * A reciter's download is a queue of surahs that one writer empties, one after the other (native ListeningStore.kt):
 * the whole recitation is all the surahs still missing.
 */
export interface Transfer {
  /** Ayahs on the device of each surah that has any, whatever the reciter's kind. */
  saved: ReadonlyMap<number, number>;
  /** Surahs still to download, the one under way first. */
  queue: readonly number[];
  /** How much of the surah under way has arrived, from 0 to 1. */
  progress: number;
  /** Surahs asked for by name in this download, finished ones included; the others only came with the whole. */
  picked: ReadonlySet<number>;
  /** The whole recitation was asked for. */
  whole: boolean;
  /** Surahs asked for that did not arrive, until they are asked for again. */
  failedSurahs: ReadonlySet<number>;
  /** The last deletion failed: told apart from `failed`, whose advice (connection, space) does not fit a deletion. */
  removalFailed?: boolean;
  /**
   * The reader itself opens offline too (offline.tsx): without it nothing downloaded can be heard offline, and
   * «تجهيز المصحف دون اتصال» prepares it.
   */
  ready?: boolean;
  stage: "idle" | "saving" | "preparing" | "failed" | "full" | "unsupported" | "removing";
  controller?: AbortController;
  /** For `full`: bytes the download still needs, and those the browser has left. */
  needed?: number;
  room?: number;
}

/** A transfer that asks for nothing more. */
const rest = {
  queue: [],
  progress: 0,
  picked: new Set<number>(),
  whole: false,
  controller: undefined,
};
const nothing: Transfer = { ...rest, saved: new Map(), failedSurahs: new Set(), stage: "idle" };

const jobs = createStore<Record<string, Transfer>>({});
let counted: Promise<void> | undefined;

/**
 * Counts each reciter's own transitions (a download, its progress, a removal, a count). A recount that finds another
 * transition made while it read the device is stale and dropped; `recheckReady`, which only says again whether the
 * reader opens offline, is not a transition and never voids one under way.
 */
const generations = new Map<string, number>();

const current = (reader: string) => jobs.snapshot()[reader] ?? nothing;

function change(reader: string, next: Partial<Transfer>) {
  generations.set(reader, (generations.get(reader) ?? 0) + 1);
  jobs.update({ ...jobs.snapshot(), [reader]: { ...current(reader), ...next } });
}

/** Each reciter's writers, the stopped ones included, until they have written their last clip. */
const writers = new Map<string, Promise<unknown>>();
/** The last deletion of single surahs of each reciter, which may run beside its writer. It never rejects. */
const deletions = new Map<string, Promise<unknown>>();

/** What is on the device, never as it was before a surah's deletion that has since been published. */
async function count(reader: string, catalog: Catalog) {
  for (;;) {
    const deletion = deletions.get(reader);
    await deletion;
    const saved = await savedAyahs(reader, catalog);
    if (deletions.get(reader) === deletion) return saved;
  }
}

/**
 * Each reciter's wait for the reader's installation. It outlives the writer that began it: a surah asked for meanwhile
 * replaces the writer, and an installation that nobody waits for is stopped and deleted (offline.tsx). Only stopping
 * the reciter's download, or deleting it, gives it up.
 */
const preparations = new Map<string, { controller: AbortController; done: Promise<void> }>();

function preparation(reader: string) {
  const known = preparations.get(reader);
  if (known) return known.done;
  const controller = new AbortController();
  const done = ensureOfflineReader(controller.signal).finally(() => {
    if (preparations.get(reader)?.controller === controller) preparations.delete(reader);
  });
  // The writer may be gone when it fails: the next one tries again.
  done.catch(() => {});
  preparations.set(reader, { controller, done });
  return done;
}

function stopPreparing(reader: string) {
  preparations.get(reader)?.controller.abort();
  preparations.delete(reader);
}

/** Rejects when [signal] stops the writer, whatever it waits for. */
const stopped = (signal: AbortSignal) =>
  new Promise<never>((_resolve, reject) => {
    signal.addEventListener("abort", () => reject(signal.reason), { once: true });
  });

export const isRunning = (job: Transfer | undefined) =>
  job?.stage === "saving" || job?.stage === "preparing";

/** Whether all of [surah] is on the device. */
function has(job: Transfer, catalog: Catalog, surah: number) {
  return (job.saved.get(surah) ?? 0) >= (catalog.surahs[surah - 1]?.count ?? 1);
}

export function ayahsSaved(job: Transfer | undefined) {
  let sum = 0;
  for (const ayahs of job?.saved.values() ?? []) sum += ayahs;
  return sum;
}

/** The surahs that are on the device whole. */
export function surahsSaved(job: Transfer | undefined, catalog: Catalog) {
  return job ? catalog.surahs.filter(({ surah }) => has(job, catalog, surah)).length : 0;
}

/** How far the download is through what was asked for: the whole recitation, or the surahs picked. */
export function downloadPercent(reader: string, job: Transfer, catalog: Catalog) {
  if (job.stage === "preparing") return 100;
  let total = 0;
  let arrived = 0;
  for (const { surah, count } of recitedSurahs(reader, catalog)) {
    if (!job.whole && !job.picked.has(surah) && !job.queue.includes(surah)) continue;
    total += count;
    const saved = Math.min(count, job.saved.get(surah) ?? 0);
    // One stopped midway before is not counted down first.
    arrived += surah === job.queue[0] ? Math.max(saved, count * job.progress) : saved;
  }
  return total ? Math.min(99, Math.floor((arrived * 100) / total)) : 0;
}

/** One surah of a reciter's download, as its row shows it. */
export type SurahDownload =
  | { kind: "missing"; failed: boolean }
  | { kind: "waiting" }
  | { kind: "running"; percent: number }
  | { kind: "saved" };

/**
 * A surah that only waits for its turn in a whole recitation is missing: a hundred rows that wait would say nothing,
 * and its button brings it forward.
 */
export function surahDownload(
  job: Transfer | undefined,
  catalog: Catalog,
  surah: number,
): SurahDownload {
  if (!job) return { kind: "missing", failed: false };
  if (surah === job.queue[0]) return { kind: "running", percent: Math.floor(job.progress * 100) };
  if (job.queue.includes(surah) && job.picked.has(surah)) return { kind: "waiting" };
  if (has(job, catalog, surah)) return { kind: "saved" };
  return { kind: "missing", failed: job.failedSurahs.has(surah) };
}

async function refresh(reader: string, catalog: Catalog, stage: Transfer["stage"] = "idle") {
  const before = generations.get(reader);
  try {
    const saved = await count(reader, catalog);
    const ready = saved.size > 0 && (await hasOfflineReader().catch(() => false));
    if (generations.get(reader) === before) change(reader, { ...rest, saved, stage, ready });
  } catch {
    // Stale too when it fails: a download started meanwhile keeps its progress and its «إلغاء».
    if (generations.get(reader) === before)
      change(reader, { ...rest, saved: new Map(), stage: "unsupported" });
  }
}

/**
 * Says again which downloads play offline, after the reader's own download finished or was removed: a reciter is
 * never offered as offline when the reader itself would not open.
 */
async function recheckReady() {
  const ready = await hasOfflineReader().catch(() => false);
  const all = jobs.snapshot();
  const next = { ...all };
  let changed = false;
  for (const [id, job] of Object.entries(all)) {
    const value = ready && job.saved.size > 0;
    if (Boolean(job.ready) === value) continue;
    next[id] = { ...job, ready: value };
    changed = true;
  }
  if (changed) jobs.update(next);
}

/** Counts every reciter once: those without a cache of their own have nothing yet. */
function countAll(catalog: Catalog) {
  counted ??= (async () => {
    watchOfflineReader(() => void recheckReady());
    let present: Set<string>;
    try {
      present = new Set(await downloadedReciters());
    } catch {
      const unsupported: Record<string, Transfer> = {};
      for (const { id } of listReciters()) unsupported[id] = { ...nothing, stage: "unsupported" };
      jobs.update(unsupported);
      return;
    }
    const counts: Record<string, Transfer> = {};
    for (const { id } of listReciters()) counts[id] = nothing;
    jobs.update({ ...counts, ...jobs.snapshot() });
    await Promise.all([...present].map((id) => refresh(id, catalog)));
    await sweepUnfinished().catch(() => {});
  })();
  return counted;
}

/** The whole recitation: every surah still missing, after those already asked for. */
export function save(reader: string, bytes: number, catalog: Catalog) {
  const job = current(reader);
  const missing = recitedSurahs(reader, catalog)
    .map(({ surah }) => surah)
    .filter((surah) => !has(job, catalog, surah) && !job.queue.includes(surah));
  return enqueue(reader, bytes, catalog, { queue: [...job.queue, ...missing], whole: true });
}

/**
 * One surah, after those asked for before it. While the whole recitation downloads, the surah is brought forward
 * instead of waiting for its turn.
 */
export async function saveSurah(reader: string, bytes: number, catalog: Catalog, surah: number) {
  const job = current(reader);
  if (has(job, catalog, surah) || (job.queue.includes(surah) && job.picked.has(surah))) return;
  const [first, ...others] = job.queue;
  const waiting = others.filter((other) => other !== surah);
  // The first one is being written, and stays first even when nobody picked it.
  const queue =
    first === undefined || first === surah
      ? [surah, ...waiting]
      : [
          first,
          ...waiting.filter((other) => job.picked.has(other)),
          surah,
          ...waiting.filter((other) => !job.picked.has(other)),
        ];
  await enqueue(reader, bytes, catalog, { queue, picked: new Set(job.picked).add(surah) });
}

/** Finishes a download whose reader does not open offline yet. */
export function prepare(reader: string, bytes: number, catalog: Catalog) {
  return enqueue(reader, bytes, catalog, {});
}

/** Records what is asked for, and starts a writer unless one is already emptying the queue. */
async function enqueue(reader: string, bytes: number, catalog: Catalog, asked: Partial<Transfer>) {
  const { stage, controller, failedSurahs } = current(reader);
  // A clip kept while its cache is being deleted would be lost.
  if (stage === "removing") return;
  const queue = asked.queue ?? [];
  change(reader, {
    ...asked,
    removalFailed: false,
    failedSurahs: new Set([...failedSurahs].filter((surah) => !queue.includes(surah))),
  });
  if (stage === "saving") return;
  const writing = start(reader, bytes, catalog);
  // It only waited for the reader's installation, which goes on and which the new writer waits for after the surahs.
  controller?.abort();
  await writing;
}

function start(reader: string, bytes: number, catalog: Catalog) {
  const writing = write(reader, bytes, catalog);
  writers.set(reader, Promise.allSettled([writers.get(reader), writing]));
  return writing;
}

/** Empties the reciter's queue, which may grow or lose waiting surahs meanwhile, then prepares the reader. */
async function write(reader: string, bytes: number, catalog: Catalog) {
  const controller = new AbortController();
  const { signal } = controller;
  // Cancelling, and asking for more, replace the writer: what the older one still reports is dropped.
  const mine = () => current(reader).controller === controller;
  change(reader, { stage: "saving", controller });
  // A persistent site is not cleared under storage pressure; the browser may say no, and the download goes on.
  void navigator.storage?.persist?.().catch(() => false);
  try {
    // Counted again: the first count of all may not have come yet.
    const saved = await count(reader, catalog);
    signal.throwIfAborted();
    const job = { ...current(reader), saved };
    change(reader, { saved, queue: job.queue.filter((surah) => !has(job, catalog, surah)) });
    let roomForAll = false;
    for (;;) {
      const { queue, whole } = current(reader);
      const surah = queue[0];
      if (surah === undefined) break;
      // The whole is measured once: its size is an estimate, which grows wrong as the long surahs come first.
      if (!whole || !roomForAll) {
        const wanted = whole ? queue : [surah];
        const needed = await bytesOf(reader, wanted, bytes, catalog);
        let room = await storageRoom();
        // What broke off elsewhere and was left goes first, then what waits in a queue. The pieces of [wanted] stay:
        // deleting them would bring no more room than fetching them again takes.
        for (const spared of [queues(), new Map([[reader, wanted]])]) {
          if (room === undefined || room >= needed) break;
          await sweepUnfinished(spared).catch(() => {});
          room = await storageRoom();
        }
        signal.throwIfAborted();
        if (room !== undefined && room < needed) {
          // The reader's installation would take the room that is missing.
          stopPreparing(reader);
          change(reader, {
            ...rest,
            failedSurahs: unfinished(reader),
            stage: "full",
            needed,
            room,
          });
          return;
        }
        roomForAll = whole;
      }
      await downloadSurah(reader, surah, catalog.surahs[surah - 1]?.count ?? 0, signal, (step) => {
        if (!mine()) return;
        const { saved: before } = current(reader);
        change(reader, {
          saved: step.ayahs ? new Map(before).set(surah, step.ayahs) : before,
          progress: step.fraction,
        });
      });
      signal.throwIfAborted();
      change(reader, {
        queue: current(reader).queue.filter((other) => other !== surah),
        progress: 0,
      });
    }
    // «إيقاف التنزيل» stays: it stops this wait, and the reader's installation unless another download or the
    // settings still want it.
    change(reader, { stage: "preparing" });
    await Promise.race([preparation(reader), stopped(signal)]);
    // Over before the count: what is asked for while the device is read starts a writer of its own.
    change(reader, { ...rest, stage: "idle", ready: current(reader).saved.size > 0 });
    await refresh(reader, catalog);
  } catch {
    // A writer stopped or replaced leaves the state to whoever did it.
    if (!mine()) return;
    change(reader, { ...rest, failedSurahs: unfinished(reader), stage: "failed" });
    await refresh(reader, catalog, "failed");
  }
}

/**
 * After a surah would not download, those behind it are given up too: the connection is gone, or the space. Only the
 * surahs picked, and the one that failed, say so on their rows.
 */
function unfinished(reader: string) {
  const { queue, picked, failedSurahs } = current(reader);
  return new Set([
    ...failedSurahs,
    ...queue.filter((surah, place) => place === 0 || picked.has(surah)),
  ]);
}

/** The surahs that each reciter's download still waits for. */
const queues = () =>
  new Map(Object.entries(jobs.snapshot()).map(([reader, { queue }]) => [reader, queue]));

/**
 * What [surahs] still need, as their share of the ayahs of the reciter's whole recitation of [bytes], less what is kept
 * of one that broke off.
 */
async function bytesOf(reader: string, surahs: readonly number[], bytes: number, catalog: Catalog) {
  // Without this count the whole surah is asked for, as if nothing of it were there.
  const kept = await unfinishedBytes(reader, surahs).catch(() => undefined);
  const { saved } = current(reader);
  const ayah = bytes / totalAyahs(reader, catalog);
  return surahs.reduce((sum, surah) => {
    const missing = (catalog.surahs[surah - 1]?.count ?? 0) - (saved.get(surah) ?? 0);
    return sum + Math.max(0, missing * ayah - (kept?.get(surah) ?? 0));
  }, 0);
}

/** Stops the reciter's download, whatever was asked for. The ayahs it finished stay. */
export async function cancel(reader: string, catalog: Catalog) {
  const { controller } = current(reader);
  if (!controller) return;
  change(reader, { ...rest, stage: "idle" });
  controller.abort();
  stopPreparing(reader);
  const before = generations.get(reader);
  // A clip being written when it stopped still arrives, and counts.
  await writers.get(reader);
  // Another download or a deletion asked for meanwhile counts for itself.
  if (generations.get(reader) === before) await refresh(reader, catalog);
}

/** Takes one surah out of the download and goes on with the others. */
export async function cancelSurah(reader: string, bytes: number, catalog: Catalog, surah: number) {
  const { queue, picked, controller } = current(reader);
  if (!queue.includes(surah)) return;
  const left = queue.filter((other) => other !== surah);
  // With surahs on the device the writer goes on to prepare the reader for them.
  if (!left.length && !surahsSaved(current(reader), catalog)) {
    await cancel(reader, catalog);
    return;
  }
  change(reader, {
    queue: left,
    picked: new Set([...picked].filter((other) => other !== surah)),
  });
  if (surah !== queue[0]) return;
  change(reader, { progress: 0 });
  const writing = start(reader, bytes, catalog);
  controller?.abort();
  await writing;
}

export async function remove(reader: string, catalog: Catalog) {
  const { controller } = current(reader);
  change(reader, { ...nothing, removalFailed: false, stage: "removing" });
  controller?.abort();
  stopPreparing(reader);
  await writers.get(reader);
  const removed = await removeAudio(reader).then(
    () => true,
    () => false,
  );
  change(reader, { removalFailed: !removed, stage: "idle" });
  await refresh(reader, catalog);
}

/**
 * Deletes one surah. It may run beside the writer, which never touches a surah that is on the device: the surah can
 * only be asked for again once it is gone from the count.
 */
export async function removeSurah(reader: string, catalog: Catalog, surah: number) {
  if (current(reader).queue.includes(surah)) return;
  const previous = deletions.get(reader);
  const deletion = (async () => {
    await previous;
    let removed = true;
    try {
      await removeSurahAudio(reader, surah, catalog.surahs[surah - 1]?.count ?? 0);
    } catch {
      removed = false;
    }
    try {
      const left = await savedAyahs(reader, catalog);
      const ready = left.size > 0 && (await hasOfflineReader().catch(() => false));
      const { stage, controller } = current(reader);
      // Nothing is left to prepare the reader for.
      const over = stage === "preparing" && !left.size;
      if (isRunning(current(reader)) && !over) {
        // The writer knows more of its own surah than this count does.
        const saved = new Map(current(reader).saved);
        const ayahs = left.get(surah);
        if (ayahs) saved.set(surah, ayahs);
        else saved.delete(surah);
        change(reader, { saved, removalFailed: !removed });
      } else {
        const end = over ? { ...rest, stage: "idle" as const } : {};
        change(reader, { ...end, saved: left, ready, removalFailed: !removed });
        if (over) {
          controller?.abort();
          stopPreparing(reader);
        }
      }
      // An empty cache would still count as a download (`hasDownload`). A writer started now waits for this.
      if (!left.size && !isRunning(current(reader))) await removeEmptied(reader);
    } catch {
      change(reader, { removalFailed: true });
    }
  })();
  deletions.set(reader, deletion);
  await deletion;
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
export function voiceSource(reader: string, transfer: Transfer | undefined, catalog: Catalog) {
  if (transfer && isRunning(transfer))
    return { kind: "downloading" as const, percent: downloadPercent(reader, transfer, catalog) };
  if (ayahsSaved(transfer) >= totalAyahs(reader, catalog) && transfer?.ready)
    return { kind: "offline" as const };
  return { kind: "streaming" as const };
}
