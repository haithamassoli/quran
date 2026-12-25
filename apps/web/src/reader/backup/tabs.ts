/**
 * A tab may be suspended when another imports. Check its generation at the point of writing, even for
 * delayed page/history saves and edits queued in IndexedDB. BroadcastChannel alone arrives too late.
 * While an import runs the generation is marked pending: no tab writes, and a tab opened meanwhile, which
 * may have read the data of before, reloads once it ends.
 */
const revision = "aywabayan.revision";
const pending = "pending:";
let channel: BroadcastChannel | undefined;
let initial: string | null | undefined;

export function currentTab() {
  if (initial === undefined) return true;
  const now = localStorage.getItem(revision);
  return now === initial && !now?.startsWith(pending);
}

/** Runs [read] while no import does, so that an export never mixes the data of two readers. */
export async function whileUnchanged<T>(read: () => Promise<T>): Promise<T> {
  if (navigator.locks) return navigator.locks.request(revision, { mode: "shared" }, read);
  // Without Web Locks, an import that ran meanwhile is seen afterwards, and the export fails rather than mix.
  const before = localStorage.getItem(revision);
  const result = await read();
  if (before?.startsWith(pending) || localStorage.getItem(revision) !== before) {
    throw new Error("An import ran during the export");
  }
  return result;
}

/**
 * Waits for the import under way to end, then reloads a tab that can no longer save. An import whose tab closed
 * half way never ends: its mark is cleared, or no tab could ever save again. Without Web Locks the storage event
 * of a finished import is all there is.
 */
function afterImport() {
  if (!navigator.locks) return;
  void navigator.locks
    .request(revision, () => {
      const now = localStorage.getItem(revision);
      if (now?.startsWith(pending)) localStorage.setItem(revision, now.slice(pending.length));
    })
    .then(() => {
      if (!currentTab()) reload();
    });
}

function reload() {
  history.replaceState(null, "", "/");
  location.reload();
}

export function watchImports() {
  try {
    initial = localStorage.getItem(revision);
  } catch {
    // Storage disabled: the reader still works in memory.
    return;
  }
  if (initial?.startsWith(pending)) afterImport();
  channel = typeof BroadcastChannel === "undefined" ? undefined : new BroadcastChannel(revision);
  function refresh() {
    if (!currentTab()) reload();
  }
  // Listened to even with BroadcastChannel: an importing tab closed half way never sends its message.
  function stored(event: StorageEvent) {
    if (event.key !== revision) return;
    if (event.newValue?.startsWith(pending)) afterImport();
    else refresh();
  }
  if (channel) channel.onmessage = reload;
  window.addEventListener("storage", stored);
  window.addEventListener("pageshow", refresh);
  return () => {
    channel?.close();
    channel = undefined;
    window.removeEventListener("storage", stored);
    window.removeEventListener("pageshow", refresh);
  };
}

/** [first] may still refuse, by throwing: nothing has changed then, and no import or export runs beside it. */
export async function replaceData(run: () => Promise<void>, first?: () => Promise<void>) {
  async function replace() {
    if (!currentTab()) throw new Error("Another tab imported");
    await first?.();
    const previous = localStorage.getItem(revision);
    const next = crypto.randomUUID();
    localStorage.setItem(revision, pending + next);
    try {
      await run();
    } catch (error) {
      if (previous === null) localStorage.removeItem(revision);
      else localStorage.setItem(revision, previous);
      throw error;
    }
    localStorage.setItem(revision, next);
    channel?.postMessage("reload");
    reload();
  }
  if (navigator.locks) await navigator.locks.request(revision, replace);
  else await replace();
}

export const receiptKey = "aywabayan.import";
export interface Receipt {
  undo: boolean;
  skipped: number;
  books: number[];
  reciters: string[];
}
