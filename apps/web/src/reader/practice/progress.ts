import { z } from "zod";
import { isSlipSign, recitationMadd, weaknessDue } from "@/lib/quran";

const count = z.number().int().nonnegative();
const page = count.min(1).max(604);
const item = z.object({
  peeks: z.record(z.string(), count).optional(),
  retries: count.optional(),
  confirmed: z.array(count).optional(),
  mastered: z.boolean().optional(),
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
const note = z
  .object({
    key: count,
    kind: z.string().min(1).max(200).optional(),
    reason: z.enum(["skipped", "added", "missing", "wrong"]),
    expected: z.string().optional().catch(undefined),
    heard: z.string().optional().catch(""),
    madd: z.string().optional().catch(undefined),
    held: z.number().optional().catch(undefined),
  })
  // These are shown as they are, so only signs the app knows; the note itself stands without them.
  .transform(({ expected, heard, madd, held, ...note }): Note => {
    if (expected && isSlipSign(expected) && (heard === undefined || isSlipSign(heard)))
      return { ...note, expected, heard };
    const length = recitationMadd(madd, held);
    return length ? { ...note, madd: length.rule, held: length.held } : note;
  });
const pageResult = z.object({
  at: count.positive().max(8640000000000000),
  words: count.positive(),
  mistakes: count,
  hints: count,
});
const result = z
  .object({
    first: count.optional(),
    surah: count.min(1).max(114).optional(),
    fromAyah: count.min(1).max(286).optional(),
    toAyah: count.min(1).max(286).optional(),
    date: count.positive().max(8640000000000000),
    seconds: count,
    verses: count,
    hints: count,
    notes: z.array(note),
    similar: z.array(count),
  })
  .refine(
    ({ surah, fromAyah, toAyah }) =>
      (surah === undefined && fromAyah === undefined && toAyah === undefined) ||
      (surah !== undefined && fromAyah !== undefined && toAyah !== undefined && fromAyah <= toAyah),
  );

// Local references and counts only. Never serialize Tilawa events or audio.
export const training = z.object({
  items: z.record(z.string(), item).optional(),
  // A damaged report must not take the plan, review queue or even the other reports with it.
  reports: z
    .array(z.unknown())
    .catch([])
    .transform((rows) =>
      rows.flatMap((row) => {
        const parsed = result.safeParse(row);
        return parsed.success ? [parsed.data] : [];
      }),
    )
    .optional(),
  plan: z
    .object({
      start: page,
      fresh: count.min(1).max(10),
      near: count.max(20),
      far: count.max(30),
      since: count,
      day: count,
      done: z.array(page),
    })
    .optional(),
  /** What a take checks besides the words, by `checkGroups`; without any, only the words. */
  checks: z.array(z.string()).optional().catch(undefined),
  /** How each page went when it was last recited whole («خريطة الحفظ»); a damaged one is dropped as a report is. */
  pages: z
    .record(z.string(), z.unknown())
    .catch({})
    .transform((rows) => {
      const pages: Record<number, PageResult> = {};
      for (const [number, row] of Object.entries(rows)) {
        const parsed = pageResult.safeParse(row);
        if (parsed.success && page.safeParse(Number(number)).success)
          pages[Number(number)] = parsed.data;
      }
      return pages;
    })
    .optional(),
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
