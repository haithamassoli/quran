import { readFileSync, statSync } from "node:fs";
import { join } from "node:path";
import type { DatabaseSync } from "node:sqlite";
import { TafsirTextSearch, tafsirIndexFormat } from "@/lib/quran";
import { answerFrom, type EntryRef, entryId } from "./answer";
import type { TafsirAnswer, TafsirQuery } from "./query";

/** Where scripts/build-tafsir-index.mjs writes, in the pack. */
const folder = "tafsir-search";

interface Manifest {
  format: number;
  studyBytes: number;
  books: number[];
}

/** The search in the tafsirs of the pack at [root], over the files scripts/build-tafsir-index.mjs made of it. */
export class PackTafsirSearch {
  private constructor(
    private engine: TafsirTextSearch,
    private books: number[],
    private pages: Map<number, number>,
    private study: DatabaseSync,
  ) {}

  /** Undefined without those files, or with files of another version or another pack: the search then says so. */
  static open(root: string, core: DatabaseSync, study: DatabaseSync) {
    try {
      const text = (name: string) => readFileSync(join(root, folder, name), "utf8");
      const bytes = (name: string) => {
        const file = readFileSync(join(root, folder, name));
        return new Int8Array(file.buffer, file.byteOffset, file.length);
      };
      // The engine builds the names of the subjects itself without this file, or when it is not of these subjects: a
      // slower first answer, and the same one.
      const names = () => {
        try {
          return bytes("topic-names.index");
        } catch {
          return null;
        }
      };
      const manifest: Manifest = JSON.parse(text("manifest.json"));
      if (manifest.format !== tafsirIndexFormat()) throw new Error("another format");
      if (manifest.studyBytes !== statSync(join(root, "quran-study.db")).size)
        throw new Error("another pack");
      const engine = new TafsirTextSearch(
        text("dictionary.txt"),
        text("topics.tsv"),
        bytes("topics.index"),
        names(),
      );
      for (const book of manifest.books) engine.addSource(String(book), bytes(`${book}.index`));
      const pages = new Map(
        core
          .prepare("SELECT ayah_key, page FROM ayah")
          .all()
          .map((row) => [Number(row.ayah_key), Number(row.page)]),
      );
      return new PackTafsirSearch(engine, manifest.books, pages, study);
    } catch (error) {
      console.warn(
        "The search in the tafsirs is off: run `pnpm --filter @aywabayan/web tafsir-index`.",
        error instanceof Error ? error.message : error,
      );
      return undefined;
    }
  }

  answer(query: TafsirQuery): Promise<TafsirAnswer> {
    const entry = this.study.prepare("SELECT text FROM tafsir WHERE ayah_key=? AND book=?");
    const read = (entries: EntryRef[]) =>
      new Map(
        entries.map((ref) => [entryId(ref), String(entry.get(ref.key, ref.book)?.text ?? "")]),
      );
    return answerFrom(this.engine, query, query.books ?? this.books, read, (key) =>
      this.pages.get(key),
    );
  }
}

/** The dictionary, for the browser's own search of the books it downloaded. */
export function readDictionary(root: string) {
  try {
    return readFileSync(join(root, folder, "dictionary.txt"), "utf8");
  } catch {
    return undefined;
  }
}
