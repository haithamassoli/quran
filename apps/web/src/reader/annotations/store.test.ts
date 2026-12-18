import { describe, expect, it } from "vitest";
import {
  type Annotation,
  type Backend,
  createAnnotationStore,
  restoredNote,
  type Written,
  withoutNote,
} from "./store";

function row(id: string, key = 1001, change: Partial<Annotation> = {}): Annotation {
  return {
    id,
    key,
    page: 1,
    book: 1,
    segment: 0,
    count: 1,
    quote: "نص",
    quoteKey: "نص",
    beforeKey: "",
    afterKey: "",
    color: "benefit",
    note: null,
    createdAt: 1,
    updatedAt: 1,
    ...change,
  };
}

/**
 * Rows in memory; a write waits for [gate] when one is given, and fails while [failing]. Writes run one after another,
 * as IndexedDB runs the readwrite transactions of one store.
 */
function memory(initial: unknown[] = []) {
  const rows = new Map<string, unknown>(initial.map((item) => [(item as Annotation).id, item]));
  let queue = Promise.resolve();
  const backend = {
    failing: false,
    gate: undefined as Promise<void> | undefined,
    rows,
    readAll: async () => [...rows.values()],
    write(decide: (stored: unknown[]) => Written) {
      const run = queue.then(async () => {
        await backend.gate;
        if (backend.failing) throw new Error("quota");
        const written = decide([...rows.values()]);
        if ("put" in written) rows.set(written.put.id, written.put);
        else if ("remove" in written) rows.delete(written.remove);
        return written;
      });
      queue = run.then(
        () => {},
        () => {},
      );
      return run;
    },
  };
  return backend satisfies Backend;
}

async function opened(backend: Backend) {
  const store = createAnnotationStore(backend);
  store.subscribe(() => {});
  await expect.poll(() => store.loaded()).toBe(true);
  return Object.assign(store, { set: (item: Annotation) => store.edit(item.id, () => item) });
}

describe("annotation store", () => {
  it("drops rows another version could have written wrong", async () => {
    const backend = memory([
      row("a"),
      { ...row("b"), color: "pink" },
      { ...row("c"), count: 0 },
      // Neither colour nor note: nothing would show it.
      { ...row("d"), color: null, note: "  " },
      "junk",
    ]);
    const store = await opened(backend);
    expect(store.all().map((item) => item.id)).toEqual(["a"]);
  });

  it("shows a write only once it is kept, and nothing of one that failed", async () => {
    const backend = memory();
    const store = await opened(backend);
    let release = () => {};
    backend.gate = new Promise((resolve) => {
      release = resolve;
    });
    const saving = store.set(row("a"));
    expect(store.all()).toEqual([]);
    release();
    expect(await saving).toBe("kept");
    expect(store.get("a")).toEqual(row("a"));

    backend.gate = undefined;
    backend.failing = true;
    expect(await store.set(row("a", 1001, { color: "review", updatedAt: 2 }))).toBe("failed");
    expect(store.get("a")?.color).toBe("benefit");
    expect(store.failed()).toBe(true);
  });

  it("re-renders only the entry whose annotation changed", async () => {
    const store = await opened(memory([row("a", 1001), row("b", 1002)]));
    const first = store.entry(1001, 1);
    const second = store.entry(1002, 1);
    await store.set(row("b", 1002, { color: "question", updatedAt: 2 }));
    expect(store.entry(1001, 1)).toBe(first);
    expect(store.entry(1002, 1)).not.toBe(second);
    expect(store.entry(1002, 1)[0]?.color).toBe("question");
  });

  it("removes an annotation left with neither colour nor note", async () => {
    const backend = memory([row("a", 1001, { note: "حاشية" })]);
    const store = await opened(backend);
    await store.set(row("a", 1001, { color: null, note: null, updatedAt: 2 }));
    expect(store.all()).toEqual([]);
    expect(backend.rows.size).toBe(0);
  });

  it("reads the rows again when another tab changed them", async () => {
    const backend = memory([row("a")]);
    let changed = () => {};
    const store = createAnnotationStore(backend, {
      post: () => {},
      listen: (then) => (changed = then),
    });
    store.subscribe(() => {});
    await expect.poll(() => store.all().length).toBe(1);
    const kept = store.entry(1001, 1);
    backend.rows.set("b", row("b", 2001));
    changed();
    await expect.poll(() => store.all().length).toBe(2);
    // The rows that did not change keep their objects, so their entries do not re-render.
    expect(store.entry(1001, 1)).toBe(kept);
  });

  it("builds each write on the row as stored, so that quick clicks change one annotation", async () => {
    const backend = memory();
    const store = await opened(backend);
    let release = () => {};
    backend.gate = new Promise((resolve) => {
      release = resolve;
    });
    // The second change is asked for while the first is still being kept, as with two quick clicks.
    const first = store.edit("a", (current) => current ?? row("a"));
    const second = store.edit("a", (current) => current && { ...current, color: "review" });
    release();
    expect([await first, await second]).toEqual(["kept", "kept"]);
    expect(backend.rows.size).toBe(1);
    expect(store.get("a")?.color).toBe("review");
  });

  it("refuses a new annotation over another tab's and shows that one instead", async () => {
    const backend = memory();
    const store = await opened(backend);
    // Another tab kept "b" over the same passage; this one has not heard of it yet.
    backend.rows.set("b", row("b"));
    const clashes = (others: readonly Annotation[]) => others.some((other) => other.id === "b");
    expect(await store.edit("a", () => row("a"), clashes)).toBe("overlap");
    expect([...backend.rows.keys()]).toEqual(["b"]);
    expect(store.entry(1001, 1).map((item) => item.id)).toEqual(["b"]);
    // A change to an annotation already kept is not a new one over another.
    expect(
      await store.edit("b", (current) => current && { ...current, color: "question" }, clashes),
    ).toBe("kept");
  });

  it("brings a deleted note back without undoing what changed since", async () => {
    const backend = memory([row("a", 1001, { note: "حاشية" })]);
    const store = await opened(backend);
    let deleted: Annotation | undefined;
    await store.edit(
      "a",
      withoutNote(2, (before) => (deleted = before)),
    );
    expect(store.get("a")?.note).toBeNull();
    if (!deleted) throw new Error("The note was not deleted");
    // Another tab changed the colour during «تراجع»'s five seconds.
    backend.rows.set("a", row("a", 1001, { color: "review", updatedAt: 3 }));
    await store.edit("a", restoredNote(deleted, 4));
    expect(store.get("a")).toMatchObject({ color: "review", note: "حاشية", updatedAt: 4 });

    // A note written since stays, and an annotation that went with its note comes back whole.
    backend.rows.set("a", row("a", 1001, { note: "أحدث", updatedAt: 5 }));
    await store.edit("a", restoredNote(deleted, 6));
    expect(backend.rows.get("a")).toMatchObject({ note: "أحدث", updatedAt: 5 });
    backend.rows.delete("a");
    await store.edit("a", restoredNote(deleted, 7));
    expect(backend.rows.get("a")).toMatchObject({ color: "benefit", note: "حاشية" });
  });
});
