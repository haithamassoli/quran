/**
 * «تلاوات مختارة»: the selected recitations as they are listed in «القارئ والسرعة» ([ExcerptList]) and as the row of
 * cards that takes the place of the surah dial while one is heard ([ExcerptStrip]). Each plays from its start when
 * pressed; the one being heard goes on as it is.
 */
import { Play } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useSyncExternalStore } from "react";
import { counted, formatNumber } from "@/lib/format";
import { type CatalogExcerpt, excerptCatalog } from "@/lib/quran";
import type { Catalog } from "../types";
import { SurahArtwork } from "./artwork";
import { Equalizer } from "./equalizer";
import type { Player } from "./player";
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

/** The recitations of [excerpts] and where they come from, beside [children]. */
export function ExcerptList({
  excerpts,
  player,
  labelledBy,
  children,
}: {
  excerpts: readonly CatalogExcerpt[];
  player: Player;
  labelledBy: string;
  children?: ReactNode;
}) {
  const t = useTranslations("Excerpts");
  const { excerpt: heard, phase } = useSyncExternalStore(
    player.subscribe,
    player.snapshot,
    player.snapshot,
  );
  return (
    <>
      <ul className="grid gap-0.5" aria-labelledby={labelledBy}>
        {excerpts.map((excerpt) => (
          <ExcerptRow
            key={excerpt.id}
            excerpt={excerpt}
            catalog={player.catalog}
            phase={heard?.info.id === excerpt.id ? phase : undefined}
            onChoose={() => player.playExcerpt(excerpt)}
          />
        ))}
      </ul>
      <div className="flex flex-wrap items-center gap-3 px-1">
        {children}
        <p className="text-muted-foreground text-xs">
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
      </div>
    </>
  );
}

function ExcerptRow({
  excerpt,
  catalog,
  phase,
  onChoose,
}: {
  excerpt: CatalogExcerpt;
  catalog: Catalog;
  /** Of the recitation when this is the one heard. */
  phase: string | undefined;
  onChoose: () => void;
}) {
  const a = useTranslations("Audio");
  const { passage, minutes } = useExcerptLabels(catalog);
  const active = phase === "playing" || phase === "loading";
  return (
    <li className="excerpt-item display-row">
      <button
        type="button"
        className="excerpt-row"
        aria-current={phase !== undefined || undefined}
        onClick={onChoose}
      >
        <SurahArtwork catalog={catalog} surah={excerpt.surah} className="excerpt-cover" />
        <span className="min-w-0 flex-1 text-start">
          <VoiceTitle voice={excerpt} />
          <span className="excerpt-note block text-sm">
            {phase === "error" ? a("audioFailed") : `${passage(excerpt)} · ${minutes(excerpt)}`}
          </span>
        </span>
        <span className="excerpt-play" aria-hidden="true">
          {active ? <Equalizer /> : <Play fill="currentColor" />}
        </span>
      </button>
    </li>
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
