// Keep one passage for an ayah range. A verse's own entry always wins over a
// range, just as in shared/data's WahyTafsirImport.
interface Entry {
  t: string;
  r?: string | null;
  f?: { number?: number | null; footnote: string }[];
}

export interface Chapter {
  passages: Record<number, string>;
  verses: Record<number, number>;
}

function plain(text: string) {
  return text.replace(/\$\d+\$/g, "").replace(/\{\[(\d+)\]\}/g, "[$1]");
}

export function parseChapter(data: Record<string, Entry>, last: number): Chapter {
  if (!data || typeof data !== "object" || Array.isArray(data)) throw new Error("Invalid chapter");
  const passages: Chapter["passages"] = {};
  const verses: Chapter["verses"] = {};
  for (const [number, entry] of Object.entries(data)) {
    if (!/^\d+$/.test(number) || typeof entry.t !== "string") throw new Error("Invalid entry");
    const ayah = Number(number);
    if (ayah < 1 || ayah > last || !entry.t.trim() || entry.t.trim() === "...") continue;
    const notes = entry.f?.map((note, i) => `[${note.number ?? i + 1}] ${plain(note.footnote)}`);
    passages[ayah] = plain(entry.t) + (notes?.length ? `\n\n${notes.join("\n")}` : "");
    verses[ayah] = ayah;
    const match = entry.r?.match(/^(\d{1,3})\s*-\s*(\d{1,3})$/);
    if (!match) continue;
    const start = Number(match[1]),
      end = Number(match[2]);
    if (start >= 1 && start <= ayah && ayah <= end && end <= last) {
      for (let verse = start; verse <= end; verse++) verses[verse] ??= ayah;
    }
  }
  return { passages, verses };
}
