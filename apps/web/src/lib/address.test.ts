import { describe, expect, it } from "vitest";
import { type Address, addressPath, parseAddress } from "./address";
import { findLink } from "./quran";

const read = (path: string) => parseAddress(new URL(path, "https://quran.test"));

/** The core's answer in the reader's terms. */
function byCore(path: string): Address | undefined {
  return findLink(path)?.address;
}

describe("the reader's own parser", () => {
  it.each([
    "/surah/2",
    "/surah/2/",
    "/surah/2/255",
    "/surah/2/255-257",
    "/surah/2/255?mode=tafsir&tafsir=saadi",
    "/surah/2/255?tafsir=irab",
    "/surah/2/255?tafsir=mokhtasar",
    "/surah/2/255?tafsir=nozool&word=3",
    "/surah/2/255-257?word=3",
    "/surah/2/255?word=0",
    "/page/50?mode=tajweed",
    "/page/50?mode=video&utm_source=x",
    "/page/604",
    "/juz/30?mode=listening&reciter=husary",
    "/hizb/60?mode=practice",
    "/#ayah-2255",
    "/#page-50",
    "/surah/2#page-50",
    "/surah/2?mode=text#ayah-1001",
    "/",
    "/offline",
    "/surah/0",
    "/surah/115",
    "/surah/02",
    "/surah/2/5-3",
    "/surah/2/5-5",
    "/surah/2/5-",
    "/surah/2/255/1",
    "/page/50/1",
    "/page/605",
    "/juz/31",
    "/hizb/61",
    "/#ayah-115001",
    "/#ayah-2000",
  ])("reads %s as the shared core does", (path) => {
    expect(read(path)).toEqual(byCore(path));
  });

  it("writes an address the core writes the same way", () => {
    for (const path of [
      "/surah/2",
      "/surah/2/255-257",
      "/surah/2/255?mode=tafsir&tafsir=saadi&word=3&reciter=husary",
      "/juz/30?mode=listening",
    ]) {
      const address = read(path);
      expect(address && addressPath(address)).toBe(path);
      expect(findLink(path)?.path).toBe(path);
    }
    const place = { kind: "ayahs", number: 2, first: 255, last: 255 } as const;
    expect(addressPath({ place, tafsir: "@irab" })).toBe("/surah/2/255?tafsir=irab");
  });

  it("leaves the ayah count of a surah to the server and the catalog", () => {
    expect(findLink("/surah/2/287")).toBeUndefined();
    expect(read("/surah/2/287")).toBeDefined();
  });
});
