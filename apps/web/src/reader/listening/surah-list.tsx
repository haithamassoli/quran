/**
 * «قائمة السور» opens «السور» (native `listening/ListeningSurahs.kt`): every surah, opened at the one being recited,
 * with where each would start again. A name or a number finds one as the reader's search does, whatever the hamza,
 * the tashkeel or the digits typed (`searchSurahNumbers` of shared/core).
 *
 * Each row says «مكية · ١١٠ آيات», «توقّفت عند الآية ٢٣» for a surah left midway, or «تُتلى الآن · الآية ١٠» with
 * three moving bars on the one heard. Choosing a row is the caller's: it plays the surah, except the one being heard,
 * which only closes the list.
 */
import { Search, X } from "lucide-react";
import { useTranslations } from "next-intl";
import { useLayoutEffect, useMemo, useRef, useState, useSyncExternalStore } from "react";
import { formatNumber } from "@/lib/format";
import { searchSurahNumbers } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { recall } from "../settings";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";
import type { Player } from "./player";

/** Rows above the current surah left in view, so it is not pinned to the top edge. */
const contextRows = 2;

/** Where [surah] would start again: the player keeps each surah's ayah as `listening-ayah-<surah>`. */
function rememberedAyah(surah: number) {
  const saved = Number(recall(`listening-ayah-${surah}`));
  return Number.isInteger(saved) && saved > 1 ? saved : 1;
}

/** Three bars that rise and fall while the voice is heard; with reduced motion they stand at uneven heights. */
function Equalizer() {
  return (
    <span className="listen-equalizer" aria-hidden="true">
      <span className="listen-bar" />
      <span className="listen-bar" />
      <span className="listen-bar" />
    </span>
  );
}

export function SurahList({
  catalog,
  player,
  onChoose,
  onClose,
}: {
  catalog: Catalog;
  player: Player;
  onChoose: (surah: number) => void;
  onClose: () => void;
}) {
  const t = useTranslations("ListeningUi");
  const surahText = useTranslations("Surah");
  const { surah: current, ayah, phase } = useSyncExternalStore(player.subscribe, player.snapshot);
  const playing = phase === "playing";
  const [query, setQuery] = useState("");
  const list = useRef<HTMLOListElement>(null);
  const matches = useMemo(() => {
    if (!query.trim()) return catalog.surahs.map((s) => s.surah);
    return searchSurahNumbers(query).filter((n) => catalog.surahs[n - 1]);
  }, [catalog, query]);
  // Only the recitation moving on to another surah changes these while the list is open: the surah it finished is
  // no longer left part way.
  // biome-ignore lint/correctness/useExhaustiveDependencies: read again when the recitation reaches another surah.
  const remembered = useMemo(
    () => new Map(catalog.surahs.map((s) => [s.surah, rememberedAyah(s.surah)])),
    [catalog, current],
  );
  // Opens at the surah being recited; every letter typed brings the best matches back to the top.
  // biome-ignore lint/correctness/useExhaustiveDependencies: only on opening and on a new query, so that the list never jumps while the reader scrolls it.
  useLayoutEffect(() => {
    // The sheet opens its dialog after this runs: measure once it is laid out.
    const frame = requestAnimationFrame(() => {
      const el = list.current;
      const scroller = el?.closest(".overflow-y-auto");
      if (!el || !scroller) return;
      if (query) {
        scroller.scrollTo({ top: 0 });
        return;
      }
      const row = el.children[Math.max(0, current - 1 - contextRows)];
      if (!row) return;
      const search = scroller.querySelector<HTMLElement>(".listen-search")?.offsetHeight ?? 0;
      scroller.scrollTo({
        top:
          row.getBoundingClientRect().top -
          scroller.getBoundingClientRect().top +
          scroller.scrollTop -
          search,
      });
    });
    return () => cancelAnimationFrame(frame);
  }, [query]);
  const note = (surah: number) => {
    if (surah === current && playing)
      return { text: t("now", { ayah: formatNumber(ayah) }), accent: true };
    const at = surah === current ? ayah : (remembered.get(surah) ?? 1);
    if (at > 1) return { text: t("stoppedAt", { ayah: formatNumber(at) }), accent: true };
    const info = catalog.surahs[surah - 1];
    const count = info?.count ?? 0;
    return {
      text: `${surahText(info?.place ? "revelation.madinah" : "revelation.makkah")} · ${surahText("ayahs", { count, formatted: formatNumber(count) })}`,
      accent: false,
    };
  };
  return (
    <Sheet title={t("surahsTitle")} onClose={onClose} size="full">
      <div className="listen-search">
        <label className="listen-field">
          <Search aria-hidden="true" />
          <input
            type="text"
            className="listen-input"
            dir={typedDirection(query)}
            value={query}
            aria-label={t("search")}
            placeholder={t("searchHint")}
            autoComplete="off"
            onChange={(e) => setQuery(e.target.value)}
          />
          {query && (
            <button
              type="button"
              className="icon-btn plain"
              aria-label={t("searchClear")}
              onClick={() => setQuery("")}
            >
              <X />
            </button>
          )}
        </label>
      </div>
      {matches.length === 0 && (
        <p className="p-6 text-muted-foreground" aria-live="polite">
          {t("none")}
        </p>
      )}
      <ol ref={list} className="listen-surahs" aria-label={t("surahsTitle")}>
        {matches.map((surah) => {
          const info = catalog.surahs[surah - 1];
          const { text, accent } = note(surah);
          const chosen = surah === current;
          return (
            <li key={surah} className="display-row">
              <button
                type="button"
                className="listen-row"
                aria-current={chosen || undefined}
                data-chosen={chosen || undefined}
                onClick={() => onChoose(surah)}
              >
                <span className="listen-tile" aria-hidden="true">
                  {formatNumber(surah)}
                </span>
                <span className="min-w-0 flex-1">
                  <span className="block font-semibold text-base">{info?.name}</span>
                  <span className="listen-note block text-sm" data-accent={accent || undefined}>
                    {text}
                  </span>
                </span>
                {chosen && playing && <Equalizer />}
              </button>
            </li>
          );
        })}
      </ol>
    </Sheet>
  );
}
