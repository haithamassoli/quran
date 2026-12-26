import * as z from "zod/mini";
import { isSlipSign, recitationMadd, weaknessDue } from "@/lib/quran";

// The schema of a stored record, in zod/mini: the same parser as zod's, behind functions of which a browser gets only
// those used here (23 KB, where zod's classes with all their methods are 38). Its errors carry no messages in words;
// nothing shows them.
const count = z.number().check(z.int(), z.nonnegative());
const page = count.check(z.gte(1), z.lte(604));
const item = z.object({
  peeks: z.optional(z.record(z.string(), count)),
  retries: z.optional(count),
  confirmed: z.optional(z.array(count)),
  mastered: z.optional(z.boolean()),
});
export interface Note {
  key: number;
  kind?: string;
  reason: "skipped" | "added" | "missing" | "wrong";
  /** The two sounds of a note on pronunciation (`recitationSlip`); without [heard], a vowel was left out. */
  expected?: string;
  heard?: string;
  /** The rule of a madd cut short, and about how many counts it was held (`recitationMadd`). */
  madd?: string;
  held?: number;
}
const note = z.pipe(
  z.object({
    key: count,
    kind: z.optional(z.string().check(z.minLength(1), z.maxLength(200))),
    reason: z.enum(["skipped", "added", "missing", "wrong"]),
    expected: z.catch(z.optional(z.string()), undefined),
    heard: z.catch(z.optional(z.string()), ""),
    madd: z.catch(z.optional(z.string()), undefined),
    held: z.catch(z.optional(z.number()), undefined),
  }),
  // These are shown as they are, so only signs the app knows; the note itself stands without them.
  z.transform(({ expected, heard, madd, held, ...note }): Note => {
    if (expected && isSlipSign(expected) && (heard === undefined || isSlipSign(heard)))
      return { ...note, expected, heard };
    const length = recitationMadd(madd, held);
    return length ? { ...note, madd: length.rule, held: length.held } : note;
  }),
);
const pageResult = z.object({
  at: count.check(z.positive(), z.lte(8640000000000000)),
  words: count.check(z.positive()),
  mistakes: count,
  hints: count,
});
const result = z
  .object({
    first: z.optional(count),
    surah: z.optional(count.check(z.gte(1), z.lte(114))),
    fromAyah: z.optional(count.check(z.gte(1), z.lte(286))),
    toAyah: z.optional(count.check(z.gte(1), z.lte(286))),
    date: count.check(z.positive(), z.lte(8640000000000000)),
    seconds: count,
    verses: count,
    hints: count,
    notes: z.array(note),
    similar: z.array(count),
  })
  .check(
    z.refine(
      ({ surah, fromAyah, toAyah }) =>
        (surah === undefined && fromAyah === undefined && toAyah === undefined) ||
        (surah !== undefined &&
          fromAyah !== undefined &&
          toAyah !== undefined &&
          fromAyah <= toAyah),
    ),
  );

// Local references and counts only. Never serialize Tilawa events or audio.
export const training = z.object({
  items: z.optional(z.record(z.string(), item)),
  // A damaged report must not take the plan, review queue or even the other reports with it.
  reports: z.optional(
    z.pipe(
      z.catch(z.array(z.unknown()), []),
      z.transform((rows) =>
        rows.flatMap((row) => {
          const parsed = result.safeParse(row);
          return parsed.success ? [parsed.data] : [];
        }),
      ),
    ),
  ),
  plan: z.optional(
    z.object({
      start: page,
      fresh: count.check(z.gte(1), z.lte(10)),
      near: count.check(z.lte(20)),
      far: count.check(z.lte(30)),
      since: count,
      day: count,
      done: z.array(page),
    }),
  ),
  /** What a take checks besides the words, by `checkGroups`; without any, only the words. */
  checks: z.catch(z.optional(z.array(z.string())), undefined),
  /** How each page went when it was last recited whole («خريطة الحفظ»); a damaged one is dropped as a report is. */
  pages: z.optional(
    z.pipe(
      z.catch(z.record(z.string(), z.unknown()), {}),
      z.transform((rows) => {
        const pages: Record<number, PageResult> = {};
        for (const [number, row] of Object.entries(rows)) {
          const parsed = pageResult.safeParse(row);
          if (parsed.success && page.safeParse(Number(number)).success)
            pages[Number(number)] = parsed.data;
        }
        return pages;
      }),
    ),
  ),
});
export type Training = z.infer<typeof training>;
export type Result = z.infer<typeof result>;
export type PageResult = z.infer<typeof pageResult>;
type Item = z.infer<typeof item>;
export type Action = "peek" | "repeat" | "confirm" | "master";

export function record(items: Record<string, Item> = {}, action: Action, keys: number[]) {
  const next = { ...items };
  // Keys identify printed words. Word zero represents the whole ayah.
  for (const key of keys) {
    const ayah = Math.floor(key / 1000);
    const word = key % 1000;
    const row = next[ayah] ?? {};
    if (action === "master") next[ayah] = { mastered: true };
    if (action === "confirm")
      next[ayah] = {
        ...row,
        mastered: false,
        confirmed: [...new Set([...(row.confirmed ?? []), word])],
      };
    if (action === "peek")
      next[ayah] = { ...row, peeks: { ...row.peeks, [word]: (row.peeks?.[word] ?? 0) + 1 } };
    if (action === "repeat") next[ayah] = { ...row, retries: (row.retries ?? 0) + 1 };
  }
  return next;
}

// Review whole ayahs for context. Mastery dismisses the reminder without erasing the user's marks or notes.
export function dueAyahs({
  items = {},
  marks,
  comparisons = {},
}: Training & { marks: Record<number, unknown>; comparisons?: Record<string, string> }) {
  const due = new Set<number>();
  for (const key of Object.keys(marks)) due.add(Math.floor(Number(key) / 1000));
  for (const pair of Object.keys(comparisons))
    for (const key of pair.split("|")) due.add(Number(key));
  for (const [id, item] of Object.entries(items)) {
    if (item.mastered) due.delete(Number(id));
    if (
      weaknessDue(
        Math.max(0, ...Object.values(item.peeks ?? {})),
        item.retries ?? 0,
        Boolean(item.confirmed?.length),
      )
    )
      due.add(Number(id));
  }
  return due;
}
