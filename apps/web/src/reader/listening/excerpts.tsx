/**
 * «تلاوات مختارة»: the selected recitations as they are listed in «القارئ» ([ExcerptGroups]) and as the row of
 * cards that takes the place of the surah dial while one is heard ([ExcerptStrip]). Each plays from its start when
 * pressed; the one being heard goes on as it is.
 */
import { ChevronDown } from "lucide-react";
import { useTranslations } from "next-intl";
import { useSyncExternalStore } from "react";
import { counted, formatNumber } from "@/lib/format";
import { type CatalogExcerpt, excerptCatalog } from "@/lib/quran";
import type { Catalog } from "../types";
import { type Favorites, isStarred, toggleStar } from "./favorites";
import type { Player } from "./player";
import { HeardMark, VoiceRow } from "./reciter-sheet";
import { useStrip } from "./strip";
import { VoiceTitle } from "./voice-title";
import "./excerpts.css";

/** What of its surah an excerpt is, in words. */
export function useExcerptLabels(catalog: Catalog) {
  const t = useTranslations("Excerpts");
  const span = ({ first, last }: CatalogExcerpt) => ({
    count: last - first + 1,
    first: formatNumber(first),
    last: formatNumber(last),
  });
  const surahOf = ({ surah }: CatalogExcerpt) => catalog.surahs[surah - 1];
  const isWhole = (excerpt: CatalogExcerpt) =>
    excerpt.first === 1 && excerpt.last === surahOf(excerpt)?.count;
  return {
    /** «مريم ١٦–٣٦», or the surah alone when it is recited whole. */
    passage: (excerpt: CatalogExcerpt) => {
      const name = surahOf(excerpt)?.name ?? "";
      return isWhole(excerpt) ? name : t("passage", { surah: name, ...span(excerpt) });
    },
    /** «تلاوة مختارة · الآيات ١٦–٣٦», under the surah's name. */
    detail: (excerpt: CatalogExcerpt) =>
      `${t("one")} · ${isWhole(excerpt) ? t("whole") : t("ayahs", span(excerpt))}`,
    minutes: ({ duration }: CatalogExcerpt) =>
      t("minutes", counted(Math.max(1, Math.round(duration / 60_000)))),
  };
}

/** What the lists of the recitations share. */
interface ListProps {
  excerpts: readonly CatalogExcerpt[];
  player: Player;
  favorites: Favorites;
  onChosen(): void;
}

/**
 * The recitations by who recites: a person with several has a row that opens them, and one with a single recitation is
 * that recitation. They come in the order of the names (shared/core Excerpts.kt). What a search leaves is shown open.
 */
export function ExcerptGroups({
  excerpts,
  player,
  favorites,
  searching,
  opened,
  onOpened,
  onChosen,
}: ListProps & {
  searching: boolean;
  /** Whose recitations are shown. The sheet keeps them, for this list goes with its tab. */
  opened: readonly string[];
  onOpened(people: readonly string[]): void;
}) {
  const t = useTranslations("Excerpts");
  const { excerpt: heard, phase } = useSyncExternalStore(
    player.subscribe,
    player.snapshot,
    player.snapshot,
  );
  const { passage, minutes } = useExcerptLabels(player.catalog);
  const groups = new Map<string, CatalogExcerpt[]>();
  for (const excerpt of excerpts) {
    const own = groups.get(excerpt.person);
    if (own) own.push(excerpt);
    else groups.set(excerpt.person, [excerpt]);
  }
  const row = (excerpt: CatalogExcerpt, title: string, note: string) => (
    <ExcerptRow
      excerpt={excerpt}
      player={player}
      starred={isStarred(favorites, "excerpts", excerpt.id)}
      phase={heard?.info.id === excerpt.id ? phase : undefined}
      title={title}
      note={note}
      onChosen={onChosen}
    />
  );
  return (
    <>
      <ul className="excerpt-groups">
        {[...groups].map(([person, own]) => {
          const [first] = own;
          const here = own.some(({ id }) => id === heard?.info.id);
          if (first && own.length === 1) {
            return (
              <li key={person} data-heard={here || undefined}>
                {row(first, person, `${passage(first)} · ${minutes(first)}`)}
              </li>
            );
          }
          const isOpen = searching || opened.includes(person);
          const surahs = own.map(({ surah }) => player.catalog.surahs[surah - 1]?.name);
          return (
            <li
              key={person}
              className="excerpt-group"
              data-heard={here || undefined}
              data-open={isOpen || undefined}
            >
              <button
                type="button"
                className="excerpt-person"
                aria-expanded={isOpen}
                // An answer has nothing to close: its matches are what was asked for.
                aria-disabled={searching || undefined}
                onClick={() => {
                  if (searching) return;
                  onOpened(
                    isOpen ? opened.filter((other) => other !== person) : [...opened, person],
                  );
                }}
              >
                <span className="min-w-0 flex-1">
                  <span className="block font-medium">{person}</span>
                  <span className="voice-note">{[...new Set(surahs)].join("، ")}</span>
                </span>
                {/* Closed, the row speaks for the one being heard inside it. */}
                {here && !isOpen && <HeardMark phase={phase} />}
                <span className="voice-note shrink-0">{t("count", counted(own.length))}</span>
                <ChevronDown className="excerpt-chevron" aria-hidden="true" />
              </button>
              {isOpen && (
                <ul aria-label={person}>
                  {own.map((excerpt) => (
                    <li key={excerpt.id}>{row(excerpt, passage(excerpt), minutes(excerpt))}</li>
                  ))}
                </ul>
              )}
            </li>
          );
        })}
      </ul>
      <ExcerptSource />
    </>
  );
}

/** The starred recitations, each by its passage and then who recites it. */
export function StarredExcerpts({ excerpts, player, favorites, onChosen }: ListProps) {
  const { excerpt: heard, phase } = useSyncExternalStore(
    player.subscribe,
    player.snapshot,
    player.snapshot,
  );
  const { passage, minutes } = useExcerptLabels(player.catalog);
  return (
    <div className="voice-rows">
      {excerpts.map((excerpt) => (
        <ExcerptRow
          key={excerpt.id}
          excerpt={excerpt}
          player={player}
          starred={isStarred(favorites, "excerpts", excerpt.id)}
          phase={heard?.info.id === excerpt.id ? phase : undefined}
          title={passage(excerpt)}
          note={`${excerpt.person} · ${minutes(excerpt)}`}
          onChosen={onChosen}
        />
      ))}
    </div>
  );
}

/** The site whose recordings they are, which it asks to be named. */
export function ExcerptSource() {
  const t = useTranslations("Excerpts");
  return (
    <p className="px-1 text-muted-foreground text-xs">
      {t.rich("source", {
        link: (chunks) => (
          <a
            href="https://www.tvquran.com"
            target="_blank"
            rel="noreferrer"
            className="excerpt-source"
          >
            {chunks}
          </a>
        ),
      })}
    </p>
  );
}

function ExcerptRow({
  excerpt,
  player,
  starred,
  phase,
  title,
  note,
  onChosen,
}: {
  excerpt: CatalogExcerpt;
  player: Player;
  starred: boolean;
  /** Of the recitation when this is the one heard. */
  phase: string | undefined;
  title: string;
  note: string;
  onChosen(): void;
}) {
  const a = useTranslations("Audio");
  const { passage } = useExcerptLabels(player.catalog);
  return (
    <VoiceRow
      name={`${passage(excerpt)}، ${excerpt.person}`}
      heard={phase}
      starred={starred}
      onStar={() => toggleStar("excerpts", excerpt.id)}
    >
      <button
        type="button"
        className="voice-choice"
        aria-current={phase !== undefined || undefined}
        onClick={() => {
          player.playExcerpt(excerpt);
          onChosen();
        }}
      >
        <span className="min-w-0 flex-1">
          <VoiceTitle voice={{ person: title, recording: excerpt.recording }} />
          <span className="voice-note">{phase === "error" ? a("audioFailed") : note}</span>
        </span>
        {phase !== undefined && <HeardMark phase={phase} />}
      </button>
    </VoiceRow>
  );
}

/** In the place of the surah dial: a card for each excerpt in the order they follow one another, over strip.ts. */
export function ExcerptStrip({ player, current }: { player: Player; current: CatalogExcerpt }) {
  const t = useTranslations("Excerpts");
  const { passage } = useExcerptLabels(player.catalog);
  const all = excerptCatalog();
  const { ref, browse } = useStrip(all.indexOf(current));
  return (
    <div className="listen-excerpts">
      <div ref={ref} role="radiogroup" aria-label={t("strip")}>
        {all.map((excerpt, i) => {
          const chosen = excerpt === current;
          return (
            // As on the dial (dial.tsx), browsing must never change the audio, which a native radio would.
            // biome-ignore lint/a11y/useSemanticElements: see above.
            <button
              type="button"
              role="radio"
              key={excerpt.id}
              className="listen-excerpt"
              aria-checked={chosen}
              tabIndex={chosen ? 0 : -1}
              onKeyDown={(e) => browse(e, i)}
              onClick={() => player.playExcerpt(excerpt)}
            >
              <span className="listen-excerpt-passage">{passage(excerpt)}</span>
              <span className="listen-excerpt-person">{excerpt.person}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
