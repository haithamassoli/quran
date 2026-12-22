/**
 * The first page of each surah, read from the pack when the site is built and written into the page's first script
 * (boot.tsx), which otherwise has to wait for the catalog before it knows which page a surah's address opens. Only
 * a hint: the reader goes by the catalog, so a site built without the pack, or a pack changed since, opens the
 * right page all the same.
 */
import { openPack } from "./pack";

let starts: number[] | undefined;

export function surahStarts() {
  starts ??= openPack()
    ?.catalog()
    .surahs.map((surah) => surah.page);
  return starts ?? [];
}
