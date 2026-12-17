import { reciterIds } from "@/lib/quran";
import messages from "../../../messages/ar.json";

/**
 * One voice of the listening mode and of the recitation in the mushaf.
 *
 * @property kind `ayah`: one file per ayah (EveryAyah); `surah`: one file per surah with the ayahs' timings.
 * @property bytes the size of the whole recitation, for the download sheet.
 */
export interface ReciterInfo {
  id: string;
  name: string;
  kind: "ayah" | "surah";
  bytes: number;
}

// The sums of the recordings, as the native catalog counts them (shared/core practice/Reciters.kt).
const sizes: Record<string, number> = {
  husary: 2_515_189_002,
  minshawi: 1_689_979_622,
  alafasy: 1_752_422_682,
  abdulbasit: 928_128_413,
  sudais: 621_640_714,
  shuraym: 1_075_384_646,
};

const names: Record<string, string> = messages.Training.readers;

/** Every voice the web app can play, in the native catalog's order. Ids name saved choices and downloads. */
export function listReciters(): ReciterInfo[] {
  return reciterIds().map((id) => ({
    id,
    name: names[id] ?? id,
    kind: "ayah",
    bytes: sizes[id] ?? 0,
  }));
}
