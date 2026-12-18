import type { Page } from "@playwright/test";

interface Seen {
  made: boolean;
  started: boolean;
}

/**
 * Watches the reader's one recitation player (src/reader/listening/player.ts) through the page's storage, for the
 * tests of an action voided while the player's code still loads: the player's constructor is the one reader of
 * `listening-surah`, and a recitation that starts writes it (`Player.move`).
 *
 * A voided action runs, or is skipped, in a callback of the promise that makes the player (reader.tsx
 * `withPlayer`), in the same task as the constructor. So once [made] reads true, a recitation it would have started
 * has already written [started]: the test says that none started without waiting for an arbitrary time.
 */
export async function watchRecitation(page: Page) {
  await page.addInitScript(() => {
    const seen = { made: false, started: false };
    Object.assign(window, { recitationSeen: seen });
    const { getItem, setItem } = Storage.prototype;
    Storage.prototype.getItem = function (this: Storage, key: string) {
      if (key === "listening-surah") seen.made = true;
      return getItem.call(this, key);
    };
    Storage.prototype.setItem = function (this: Storage, key: string, value: string) {
      if (key === "listening-surah") seen.started = true;
      setItem.call(this, key, value);
    };
  });
  const seen = () =>
    page.evaluate(() => (window as unknown as { recitationSeen: Seen }).recitationSeen);
  return {
    /** The player has been made, and whatever waited for it has run. */
    made: async () => (await seen()).made,
    /** A recitation started. */
    started: async () => (await seen()).started,
  };
}
