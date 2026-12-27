import { expect, it, vi } from "vitest";
import { localized } from "./full";

// The code of a feature is asked for more than once: to have it early, and again after a failure. Another component
// would take the place of the one on the screen, and what the reader wrote in it would be gone.
it("asks for a feature that failed again, and gives one component from then on", async () => {
  const code = vi.fn(async () => () => null).mockRejectedValueOnce(new Error("offline"));
  const load = localized(code);
  await expect(load()).rejects.toThrow("offline");
  expect(await load()).toBe(await load());
});
