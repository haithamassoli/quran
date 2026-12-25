import { useMemo } from "react";
import { answeredPairs, type SimilarSlipInfo } from "@/lib/quran";
import { practicePreferences, usePracticeSettings } from "../practice/settings";
import { pairId } from "../similar/ids";
import type { Answer, Command, PairResult, Request } from "./model";
import { memorizedBook, sendHifz } from "./store";

/** The comparisons the reader saved to review, as shared/core names them: it asks about those too. */
const keptOf = (comparisons: Record<string, string> = {}) => Object.keys(comparisons).map(pairId);
export function useKeptPairs() {
  const { comparisons } = usePracticeSettings();
  return useMemo(() => keptOf(comparisons), [comparisons]);
}

/**
 * Keeps the similar ayahs the take of the time [at] mixed, again after each change to it: a note dismissed takes its
 * pair back, and one that was never said needs no taking back. Says whether the record has any of them, and whether
 * it was `saved`.
 */
export function takePairs(at: number) {
  let said = false;
  return (slips: SimilarSlipInfo[]) => {
    const results: PairResult[] = JSON.parse(memorizedBook()?.slipPairs(slips) ?? "[]");
    const saved = !(said || results.length) || sendHifz({ type: "pairs", at, results });
    said ||= results.length > 0;
    return { mixed: results.length > 0, saved };
  };
}

/** What a finished test of the time [at] says of similar ayahs, to go before the test itself in one write. */
export function testPairs(at: number, answers: Answer[]): Command[] {
  if (!memorizedBook()) return [];
  const kept = keptOf(practicePreferences().comparisons);
  const results: PairResult[] = JSON.parse(answeredPairs(JSON.stringify(answers), kept));
  return results.length ? [{ type: "pairs", at, results }] : [];
}

/** A test of [pairs] alone. */
export const pairsRequest = (pairs: string[]): Request => ({
  firstPage: 1,
  lastPage: 604,
  kinds: ["similar"],
  count: pairs.length,
  pairs,
});
