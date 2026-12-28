import { Check, Search, Star, X } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type ReactNode,
  useEffect,
  useId,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { flushSync } from "react-dom";
import { formatNumber } from "@/lib/format";
import type { CatalogReciter } from "@/lib/quran";
import { typedDirection } from "@/lib/typed-direction";
import { Segmented } from "../segmented";
import { Sheet } from "../sheet";
import { Equalizer } from "./equalizer";
import { ExcerptGroups, ExcerptSource, StarredExcerpts } from "./excerpts";
import { type Favorites, isStarred, toggleStar, useFavorites, withStars } from "./favorites";
import { ownPlace, type Player } from "./player";
import { searchExcerpts, searchReciters, surahIn } from "./reciters";
import { useTransfers, voiceSource } from "./saved";
import { ReciterTitle } from "./voice-title";
import "./reciter-sheet.css";

const tabs = ["reciters", "excerpts", "favorites"] as const;
type Tab = (typeof tabs)[number];

/** Each tab, and the line in its place when a search finds nothing in it. */
const words = {
  reciters: { tab: "reciters", none: "none" },
  excerpts: { tab: "excerpts", none: "noneExcerpts" },
  favorites: { tab: "favorites", none: "noneFavorites" },
} as const;

/**
 * «القارئ» (native ListeningVoices.kt): the reciters, the selected recitations by who recites them, and what is starred
 * of both, under one search. It opens on the tab of what is heard, and a choice closes it.
 */
export function ReciterSheet({ player, onClose }: { player: Player; onClose(): void }) {
  const t = useTranslations("Audio");
  const ids = useId();
  const state = useSyncExternalStore(player.subscribe, player.snapshot, player.snapshot);
  const [query, setQuery] = useState("");
  const [tab, setTab] = useState<Tab>(state.excerpt ? "excerpts" : "reciters");
  // The voice chosen when the sheet opened leads the list and stays there while it is open: a row that jumped to
  // the top under the reader's pointer would be lost.
  const [opened] = useState(state.reader);
  const [people, showPeople] = useState<readonly string[]>(
    state.excerpt ? [state.excerpt.info.person] : [],
  );
  const favorites = useFavorites();
  // A row that loses its star stays in the favorites until the tab is left, for a star taken by mistake.
  const [listed, list] = useState(favorites);
  const reciters = useMemo(() => leading(searchReciters(query), opened), [query, opened]);
  const excerpts = useMemo(() => searchExcerpts(query), [query]);
  const shown = withStars(listed, favorites);
  const starred = {
    reciters: reciters.filter(({ id }) => shown.reciters.includes(id)),
    excerpts: excerpts.filter(({ id }) => shown.excerpts.includes(id)),
  };
  const count = {
    reciters: reciters.length,
    excerpts: excerpts.length,
    favorites: starred.reciters.length + starred.excerpts.length,
  };
  const searching = query.trim() !== "";
  const elsewhere =
    count[tab] > 0
      ? undefined
      : (["reciters", "excerpts"] as const).find((other) => other !== tab && count[other] > 0);
  const show = (next: Tab) => {
    list(favorites);
    setTab(next);
  };
  const head = useRef<HTMLDivElement>(null);
  // The button that asked is gone with the list it stood in: the tab it chose takes the focus.
  const reveal = (next: Tab) => {
    flushSync(() => show(next));
    head.current?.querySelector<HTMLElement>('[aria-checked="true"]')?.focus();
  };
  const body = useRef<HTMLDivElement>(null);
  const pane = useRef<HTMLDivElement>(null);
  // The first of another tab or of other matches: the sheet scrolls, or on a phone on its side the list alone.
  // biome-ignore lint/correctness/useExhaustiveDependencies: they say when, and are not read.
  useLayoutEffect(() => {
    body.current?.scrollTo({ top: 0 });
    pane.current?.scrollTo({ top: 0 });
  }, [tab, query]);
  // The recitation heard as the sheet opened may be far down its tab; a reciter leads the list. A frame later: the dialog opens after the effects
  // of what is in it, and has no layout before.
  useEffect(() => {
    const frame = requestAnimationFrame(() => {
      pane.current
        ?.querySelector(".excerpt-groups > [data-heard]")
        ?.scrollIntoView({ block: "start" });
    });
    return () => cancelAnimationFrame(frame);
  }, []);
  const rows = (voices: readonly CatalogReciter[]) => (
    <ReciterRows
      voices={voices}
      player={player}
      favorites={favorites}
      label={t("reciters")}
      onChosen={onClose}
    />
  );
  return (
    <Sheet title={t("reciter")} onClose={onClose} bodyRef={body}>
      {/* On a phone on its side the search and the list are side by side, each scrolling (reader.css). */}
      <div className="sheet-split voices gap-3 p-4">
        <div className="sheet-pane">
          <div ref={head} className="voice-head">
            <ReciterSearch
              query={query}
              onQuery={setQuery}
              label={t("searchAll")}
              hint={t("searchAll")}
            />
            <Segmented
              className="voice-filter"
              label={t("show")}
              value={tab}
              choices={tabs.map((value) => ({
                value,
                // «٠» beside a word reads as a full stop: a tab where nothing was found has its name alone.
                label:
                  searching && count[value] > 0
                    ? t("found", { tab: t(words[value].tab), count: formatNumber(count[value]) })
                    : t(words[value].tab),
              }))}
              onChange={show}
            />
          </div>
        </div>
        <div ref={pane} className="sheet-pane">
          <div className="voice-list">
            {count[tab] === 0 && (searching || tab !== "favorites") && (
              <div role="status" className="grid justify-items-center gap-3 py-4 text-center">
                <p className="text-muted-foreground">{t(words[tab].none)}</p>
                {elsewhere && (
                  <button type="button" className="pill" onClick={() => reveal(elsewhere)}>
                    {t(elsewhere === "reciters" ? "foundReciters" : "foundExcerpts")}
                  </button>
                )}
              </div>
            )}
            {tab === "reciters" && rows(reciters)}
            {tab === "excerpts" && count.excerpts > 0 && (
              <ExcerptGroups
                excerpts={excerpts}
                player={player}
                favorites={favorites}
                searching={searching}
                opened={people}
                onOpened={showPeople}
                onChosen={onClose}
              />
            )}
            {tab === "favorites" && !searching && count.favorites === 0 && (
              <div className="voice-empty">
                <span>
                  <Star aria-hidden="true" />
                </span>
                <p className="font-semibold">{t("emptyFavorites")}</p>
                <p className="text-muted-foreground text-sm">{t("emptyFavoritesHint")}</p>
              </div>
            )}
            {tab === "favorites" && starred.reciters.length > 0 && (
              <section className="voice-group" aria-labelledby={`${ids}-reciters`}>
                <h3 id={`${ids}-reciters`} className="voice-title">
                  {t("reciters")}
                </h3>
                {rows(starred.reciters)}
              </section>
            )}
            {tab === "favorites" && starred.excerpts.length > 0 && (
              <section className="voice-group" aria-labelledby={`${ids}-excerpts`}>
                <h3 id={`${ids}-excerpts`} className="voice-title">
                  {t("excerptsTitle")}
                </h3>
                <StarredExcerpts
                  excerpts={starred.excerpts}
                  player={player}
                  favorites={favorites}
                  onChosen={onClose}
                />
                <ExcerptSource />
              </section>
            )}
          </div>
        </div>
      </div>
    </Sheet>
  );
}

/** [items] with the one of [id] first. */
function leading<T extends { id: string }>(items: readonly T[], id: string): T[] {
  return [...items].sort((a, b) => Number(b.id === id) - Number(a.id === id));
}

function ReciterRows({
  voices,
  player,
  favorites,
  label,
  onChosen,
}: {
  voices: readonly CatalogReciter[];
  player: Player;
  favorites: Favorites;
  label: string;
  /** Also for the voice that is heard already. Not for the arrow keys, which only pass through the voices. */
  onChosen(): void;
}) {
  const t = useTranslations("Audio");
  const group = useId();
  const state = useSyncExternalStore(player.subscribe, player.snapshot, player.snapshot);
  const transfers = useTransfers(player.catalog);
  const { surah: own } = ownPlace(state);
  // An arrow key is down, and the browser clicks the radio it moves to. Ended by that click or by the next press, not by
  // the key coming up: the focus may be in the search by then.
  const passing = useRef(false);
  return (
    <div role="radiogroup" aria-label={label} className="voice-rows">
      {voices.map((reciter) => {
        const heard = !state.excerpt && reciter.id === state.reader;
        const source = voiceSource(reciter.id, transfers[reciter.id], player.catalog);
        // The surah the voice would start at when it lacks the one the reader is in.
        const start = surahIn(reciter.id, own, player.catalog);
        const surah = start === own ? undefined : player.catalog.surahs[start - 1]?.name;
        return (
          <VoiceRow
            key={reciter.id}
            name={reciter.name}
            heard={heard ? state.phase : undefined}
            starred={isStarred(favorites, "reciters", reciter.id)}
            onStar={() => toggleStar("reciters", reciter.id)}
          >
            {/* A real radio, drawn by the row: arrow keys move the choice, and the voice changes with it. Space, Enter
                or a press settles on it. */}
            <label
              className="voice-choice"
              onPointerDown={() => {
                passing.current = false;
              }}
            >
              <input
                type="radio"
                name={group}
                className="sr-only"
                checked={heard}
                onChange={() => player.setReader(reciter.id)}
                onKeyDown={(e) => {
                  passing.current = e.key.startsWith("Arrow");
                  // None is chosen while a selected recitation is heard: Enter chooses, as Space does by itself.
                  if (e.key !== "Enter") return;
                  // Or the same press would open the sheet again, from the button that has the focus by then.
                  e.preventDefault();
                  e.currentTarget.click();
                }}
                onClick={() => {
                  if (!passing.current) onChosen();
                  passing.current = false;
                }}
              />
              <span className="min-w-0 flex-1">
                <ReciterTitle reciter={reciter} />
                <span className="voice-note" data-source={source.kind}>
                  {source.kind === "offline"
                    ? t("offline")
                    : source.kind === "downloading"
                      ? t("percent", { percent: formatNumber(source.percent) })
                      : t("streaming")}
                  {surah && ` · ${t("startsAt", { surah })}`}
                </span>
              </span>
              {heard && <HeardMark phase={state.phase} />}
            </label>
          </VoiceRow>
        );
      })}
    </div>
  );
}

/** One voice of a list: what chooses it ([children]) and its star beside it, for a button cannot stand in another. */
export function VoiceRow({
  name,
  heard,
  starred,
  onStar,
  children,
}: {
  /** For the star, which stands apart from the words of its row. */
  name: string;
  /** The phase of the recitation when this is the one heard. */
  heard: string | undefined;
  starred: boolean;
  onStar(): void;
  children: ReactNode;
}) {
  const t = useTranslations("Audio");
  const label = t(starred ? "unstar" : "star", { name });
  return (
    <div className="voice-row" data-heard={heard === undefined ? undefined : ""}>
      {children}
      <button
        type="button"
        className="voice-star"
        data-starred={starred || undefined}
        aria-label={label}
        title={label}
        onClick={onStar}
      >
        <Star aria-hidden="true" fill={starred ? "currentColor" : "none"} />
      </button>
    </div>
  );
}

/** The bars move while the voice is heard; a pause leaves a tick, for the choice stays. */
export function HeardMark({ phase }: { phase: string }) {
  return (
    <span className="voice-mark" aria-hidden="true">
      {phase === "playing" || phase === "loading" ? <Equalizer /> : <Check />}
    </span>
  );
}

/** The search of a list of voices: any part of a name, with or without hamza and tashkeel. */
export function ReciterSearch({
  query,
  onQuery,
  label,
  hint,
}: {
  query: string;
  onQuery(query: string): void;
  label: string;
  hint: string;
}) {
  const t = useTranslations("Audio");
  const id = useId();
  return (
    <search className="relative">
      <label htmlFor={id} className="sr-only">
        {label}
      </label>
      <Search
        aria-hidden="true"
        className="pointer-events-none absolute inset-y-0 start-3.5 my-auto size-4.5 text-muted-foreground"
      />
      <input
        id={id}
        // Not type="search": its clear control cannot be placed on the right side in a right-to-left page.
        type="text"
        inputMode="search"
        enterKeyHint="search"
        autoComplete="off"
        spellCheck={false}
        dir={typedDirection(query)}
        value={query}
        placeholder={hint}
        className="reciter-search"
        onChange={(e) => onQuery(e.target.value)}
        onKeyDown={(e) => {
          // Escape empties the field first; a second one closes the sheet.
          if (e.key === "Escape" && query) {
            e.preventDefault();
            e.stopPropagation();
            onQuery("");
          }
        }}
      />
      {query && (
        <button
          type="button"
          className="icon-btn absolute inset-y-0 end-1 my-auto"
          aria-label={t("clearSearch")}
          title={t("clearSearch")}
          onClick={() => onQuery("")}
        >
          <X />
        </button>
      )}
    </search>
  );
}
