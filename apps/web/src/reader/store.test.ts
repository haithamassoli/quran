import { expect, it, vi } from "vitest";
import { createStore } from "./store";

it("publishes a stable download snapshot even while a sheet is closed", () => {
  const store = createStore({ percent: 0 });
  const listener = vi.fn(store.snapshot);
  const unsubscribe = store.subscribe(listener);
  const progress = { percent: 50 };
  store.update(progress);
  expect(listener).toHaveReturnedWith(progress);
  expect(store.snapshot()).toBe(progress);

  unsubscribe();
  store.update({ percent: 100 });
  expect(listener).toHaveBeenCalledTimes(1);
  expect(store.snapshot().percent).toBe(100);
});
