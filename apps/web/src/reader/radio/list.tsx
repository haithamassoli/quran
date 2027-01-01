import { Star } from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useId, useLayoutEffect, useMemo, useRef, useState } from "react";
import { programsOf, type RadioProgram, type RadioSection, radioCatalog } from "@/lib/quran/radio";
import { isStarred, toggleStar, useFavorites } from "../listening/favorites";
import { HeardMark, ReciterSearch, VoiceRow } from "../listening/reciter-sheet";
import { matching } from "../listening/reciters";
import { Header, MiniPlayer, Scene } from "./parts";
import type { RadioPlayer, RadioState } from "./player";

/** What a list is of. */
export type Listing = RadioSection | "favorites" | "search";

/** Longer lists have a search over them. */
const MANY = 20;

/**
 * The programs of one section, the starred ones, or a search through them all (native `radio/RadioList.kt`). A press
 * plays and stays here, as a listener may try several; one with a picture opens the player, which has room for it.
 */
export function RadioList({
  listing,
  radio,
  state,
  toggle,
  openPlayer,
  onBack,
}: {
  listing: Listing;
  radio: RadioPlayer;
  state: RadioState;
  toggle: () => void;
  openPlayer: () => void;
  onBack: () => void;
}) {
  const t = useTranslations("Radio");
  const [query, setQuery] = useState("");
  const { radio: starred } = useFavorites();
  const stars = listing === "favorites" ? starred : undefined;
  const all = useMemo(
    () =>
      listing === "search"
        ? radioCatalog()
        : listing === "favorites"
          ? radioCatalog().filter(({ id }) => stars?.includes(id))
          : programsOf(listing),
    [listing, stars],
  );
  const typed = query.trim();
  const found = useMemo(
    () =>
      listing === "search" && !typed ? [] : matching(all, typed, ({ searchText }) => searchText),
    [all, listing, typed],
  );
  const scroller = useRef<HTMLDivElement>(null);
  // biome-ignore lint/correctness/useExhaustiveDependencies: every letter changes the matches, whose first are at the top.
  useLayoutEffect(() => {
    scroller.current?.scrollTo({ top: 0 });
  }, [typed]);
  const play = (program: RadioProgram) => {
    if (program === state.program && !program.picture) radio.toggle();
    else radio.play(program);
    if (program.picture) openPlayer();
  };
  const own = listing !== "search" && listing !== "favorites";
  return (
    <Scene section={own ? listing : undefined}>
      <Header title={own ? t(`sections.${listing}`) : t(listing)} onBack={onBack} />
      {/* Not taken from under what was typed when a star fewer makes the list short. */}
      {(listing === "search" || all.length >= MANY || query) && (
        <div className="radio-search">
          <ReciterSearch
            query={query}
            onQuery={setQuery}
            label={t("search")}
            hint={t("searchHint")}
          />
        </div>
      )}
      <div ref={scroller} className="radio-scroll">
        <div className="radio-list">
          {byGroup(found).map(([group, programs]) => (
            <Group key={group ?? ""} name={group}>
              {programs.map((program) => {
                const chosen = state.begun && program === state.program;
                const phase = state.playing ? "playing" : "paused";
                return (
                  <VoiceRow
                    key={program.id}
                    // The parts of one surah and the recitations of one reciter share their name.
                    name={`${program.name}، ${program.detail}`}
                    heard={chosen ? phase : undefined}
                    starred={isStarred({ radio: starred }, "radio", program.id)}
                    onStar={() => toggleStar("radio", program.id)}
                  >
                    <button
                      type="button"
                      className="voice-choice"
                      aria-pressed={chosen && state.playing}
                      onClick={() => play(program)}
                    >
                      <span className="min-w-0 flex-1">
                        <span className="block font-semibold text-base">{program.name}</span>
                        <span className="voice-note">{program.detail}</span>
                      </span>
                      {chosen && <HeardMark phase={phase} />}
                    </button>
                  </VoiceRow>
                );
              })}
            </Group>
          ))}
          {typed && !found.length && (
            <p role="status" className="py-8 text-center text-muted-foreground">
              {t("none")}
            </p>
          )}
          {listing === "favorites" && !all.length && (
            <div className="voice-empty">
              <span>
                <Star aria-hidden="true" />
              </span>
              <p className="font-semibold">{t("emptyFavorites")}</p>
              <p className="text-muted-foreground text-sm">{t("emptyFavoritesHint")}</p>
            </div>
          )}
        </div>
      </div>
      {state.begun && <MiniPlayer state={state} toggle={toggle} open={openPlayer} />}
    </Scene>
  );
}

/** Joined into one piece under its name, if it has one. */
function Group({ name, children }: { name: string | undefined; children: ReactNode }) {
  const id = useId();
  if (!name) return <div className="voice-rows">{children}</div>;
  return (
    <section className="voice-group" aria-labelledby={id}>
      <h2 id={id} className="voice-title">
        {name}
      </h2>
      <div className="voice-rows">{children}</div>
    </section>
  );
}

function byGroup(programs: readonly RadioProgram[]) {
  const groups = new Map<string | undefined, RadioProgram[]>();
  for (const program of programs) {
    const members = groups.get(program.group);
    if (members) members.push(program);
    else groups.set(program.group, [program]);
  }
  return [...groups];
}
