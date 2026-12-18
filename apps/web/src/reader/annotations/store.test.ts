import { describe, expect, it } from "vitest";
import { type Annotation, type Backend, createAnnotationStore } from "./store";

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

/** Rows in memory; a write waits for [release] when one is given, and fails while [failing]. */
function memory(initial: unknown[] = []) {
  const rows = new Map<string, unknown>(initial.map((item) => [(item as Annotation).id, item]));
  const backend = {
    failing: false,
    gate: undefined as Promise<void> | undefined,
    rows,
    readAll: async () => [...rows.values()],
    async put(item: Annotation) {
      await backend.gate;
      if (backend.failing) throw new Error("quota");
      rows.set(item.id, item);
    },
    async remove(id: string) {
      await backend.gate;
      if (backend.failing) throw new Error("quota");
      rows.delete(id);
    },
  };
  return backend satisfies Backend;
}

async function opened(backend: Backend) {
  const store = createAnnotationStore(backend);
  let published = 0;
  store.subscribe(() => published++);
  await expect.poll(() => store.loaded()).toBe(true);
  return { store, published: () => published };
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
    const { store } = await opened(backend);
    expect(store.all().map((item) => item.id)).toEqual(["a"]);
  });

  it("shows a write only once it is kept, and nothing of one that failed", async () => {
    const backend = memory();
    const { store } = await opened(backend);
    let release = () => {};
    backend.gate = new Promise((resolve) => {
      release = resolve;
    });
    const saving = store.save(row("a"));
    expect(store.all()).toEqual([]);
    release();
    expect(await saving).toBe(true);
    expect(store.get("a")).toEqual(row("a"));

    backend.gate = undefined;
    backend.failing = true;
    expect(await store.save(row("a", 1001, { color: "review", updatedAt: 2 }))).toBe(false);
    expect(store.get("a")?.color).toBe("benefit");
    expect(store.failed()).toBe(true);
  });

  it("re-renders only the entry whose annotation changed", async () => {
    const { store } = await opened(memory([row("a", 1001), row("b", 1002)]));
    const first = store.entry(1001, 1);
    const second = store.entry(1002, 1);
    await store.save(row("b", 1002, { color: "question", updatedAt: 2 }));
    expect(store.entry(1001, 1)).toBe(first);
    expect(store.entry(1002, 1)).not.toBe(second);
    expect(store.entry(1002, 1)[0]?.color).toBe("question");
  });

  it("removes an annotation left with neither colour nor note", async () => {
    const backend = memory([row("a", 1001, { note: "حاشية" })]);
    const { store } = await opened(backend);
    await store.save(row("a", 1001, { color: null, note: null, updatedAt: 2 }));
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
});
