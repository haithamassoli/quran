import { readData } from "../data";
import { loadSimilarPlaces } from "../features";
import { keptText } from "../kept-text";
import type { SimilarPage } from "./pages";
import { similarUrl } from "./parts";

/** A line a surah, a digit an ayah: 1 for one with a card. */
let list: Promise<string[]> | undefined;
function read() {
  list ??= keptText(similarUrl("cards"), (text) => {
    if (!/^(?:[01]+\n){114}$/.test(text)) throw new Error("Not the list of ayahs with a card");
    return text.split("\n");
  });
  list.catch(() => {
    list = undefined;
  });
  return list;
}

/**
 * Whether the scholars' table has a card of the ayah [key]: all that the sheet of an ayah asks of it. From the list the
 * server made with the core, a kilobyte, where the table takes forty and brings the core to read it.
 */
export async function hasCards(key: number) {
  try {
    return (await read())[Math.floor(key / 1000) - 1]?.[(key % 1000) - 1] === "1";
  } catch {
    // Offline in a mushaf downloaded before there was a list: the copy of the table it has says the same.
    const load = await loadSimilarPlaces();
    return (await load()).has(key);
  }
}

/** What the cards of the ayahs of [page] are made of, for the sheet of an ayah to ask for ahead of the press. */
export const readSimilarPage = (page: number) => readData<SimilarPage>(`similar/${page}`);
