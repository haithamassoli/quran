import { formatNumber } from "@/lib/format";
import { hifzJuzRequest, hifzQuickRequest } from "@/lib/quran";
import type { Examiner, Marking, Request, SavedTest, Suggestion, TestKind } from "./model";
import type { Words } from "./words";

/** A test about to be taken. */
export interface Setup {
  kind: TestKind;
  title: string;
  request: Request;
  /** What the record calls it: a test the reader kept, or was offered. */
  name?: string;
  /** Makes it an exam. */
  marking?: Marking;
  examiner?: Examiner;
  /** «تجربة لا تُسجَّل»: nothing at all is written of it. */
  trial?: boolean;
}

export const quickTest = ({ t }: Words): Setup => ({
  kind: "quick",
  title: t("test.quick"),
  request: JSON.parse(hifzQuickRequest()),
});
export const juzTest = (juz: number, { t }: Words): Setup => ({
  kind: "juz",
  title: t("testJuz", { juz: formatNumber(juz) }),
  request: JSON.parse(hifzJuzRequest(juz)),
});
export const savedTest = ({ name, request, marking, examiner, dry }: SavedTest): Setup => ({
  kind: marking ? "exam" : "practice",
  title: name,
  name,
  request,
  ...(marking && { marking, examiner: examiner ?? "app" }),
  trial: dry,
});
/** A finished juz is tested as one is from «اليوم», so that the two stand beside each other. */
export function suggestedTest({ kind, request, count }: Suggestion, words: Words): Setup {
  if (kind === "juz") return juzTest(count, words);
  const name = words.t(`suggestion.${kind}`);
  return { kind: "practice", title: name, name, request };
}
