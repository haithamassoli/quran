import {
  CircleHelp,
  Clock,
  Flag,
  GraduationCap,
  Layers2,
  Pin,
  Play,
  Sun,
  TriangleAlert,
} from "lucide-react";
import type { Strength, Suggestion } from "./model";
import { useKeptPairs } from "./pairs";
import { Section } from "./parts";
import { type Setup, suggestedTest } from "./setup";
import type { Hifz } from "./store";
import type { Words } from "./words";

/** The picture of each, and the strength whose colours say why it is offered; similar ayahs are of none. */
const looks: Record<Suggestion["kind"], { Icon: typeof Clock; strength?: Strength }> = {
  goal: { Icon: Flag, strength: "fair" },
  slips: { Icon: TriangleAlert, strength: "weak" },
  pairs: { Icon: Layers2 },
  juz: { Icon: GraduationCap, strength: "strong" },
  weak: { Icon: Pin, strength: "weak" },
  idle: { Icon: Clock, strength: "fair" },
  untested: { Icon: CircleHelp, strength: "fair" },
  calm: { Icon: Sun, strength: "strong" },
};

/** Why it is offered. A plan that hides its counts keeps what is no count of the reader's faults. */
function lineOf({ kind, count }: Suggestion, { t, n }: Words, quiet: boolean) {
  switch (kind) {
    case "goal":
      return t("goalDays", n(count));
    case "juz":
      return t("juz", { number: n(count).formatted });
    case "calm":
      return t("fromFirm");
  }
  if (quiet) return undefined;
  if (kind === "idle") return t("sinceDays", n(count));
  return t(kind === "slips" ? "ayahCount" : kind === "pairs" ? "similarPlaces" : "pages", n(count));
}

/** «مقترح لك»: tests made from the record (`hifzSuggestions` in shared/core), each begun with one tap. */
export function Suggestions({
  hifz: { book, today, record },
  words,
  start,
}: {
  hifz: Hifz;
  words: Words;
  start: (setup: Setup) => void;
}) {
  const { t, places } = words;
  const offers: Suggestion[] = JSON.parse(book.suggestions(today, useKeptPairs()));
  if (!offers.length) return null;
  return (
    <Section title={t("suggested")}>
      <div className="hifz-offers">
        {offers.map((offer) => {
          const { Icon, strength } = looks[offer.kind];
          const line = lineOf(offer, words, record.plan.quiet);
          return (
            <button
              key={offer.kind}
              type="button"
              className="hifz-offer"
              data-strength={strength}
              onClick={() => start(suggestedTest(offer, words))}
            >
              <span className="mb-auto flex items-center justify-between pb-3" aria-hidden>
                <Icon className="size-6" />
                <Play className="size-5 fill-current" />
              </span>
              <span className="text-lg leading-snug font-bold">
                {t(`suggestion.${offer.kind}`)}
              </span>
              {line && <span className="text-sm">{line}</span>}
              {offer.places.length > 0 && (
                <span className="text-sm font-semibold opacity-85">{places(offer.places)}</span>
              )}
            </button>
          );
        })}
      </div>
    </Section>
  );
}
