/**
 * «الإذاعة», ported from the native screens (`radio/RadioScreen.kt` and its siblings), over the listening mode that
 * opens it: what was heard last with its button and the sections under it (this file), the list of a section, of the
 * starred programs or of a search (list.tsx), and the player (screen.tsx).
 *
 * Its [RadioPlayer] belongs to the page and goes on when the screen closes. reader.tsx gives it the system's media
 * controls while it has the turn (turn.ts).
 */
import { Search, Star } from "lucide-react";
import { useTranslations } from "next-intl";
import { useEffect, useEffectEvent, useState, useSyncExternalStore } from "react";
import { type RadioSection, radioSections } from "@/lib/quran/radio";
import { coloursOf } from "../listening/palettes";
import { useSectionNote } from "./labels";
import { type Listing, RadioList } from "./list";
import { Header, HeardWords, PlayButton, Scene } from "./parts";
import { type RadioState, radioPlayer } from "./player";
import { RadioScreen } from "./screen";
import { paletteOf, SectionBadge } from "./sections";
import "../listening/listening.css";
import "../listening/reciter-sheet.css";
import "./radio.css";

/** What stands over the sections: a list, the player, or the player over the list it was opened from. */
type View = { list?: Listing; player?: boolean };

export function Radio({ onClose }: { onClose: () => void }) {
  const t = useTranslations("Radio");
  const radio = radioPlayer();
  const state = useSyncExternalStore(radio.subscribe, radio.snapshot);
  const [view, setView] = useState<View>({});
  const openPlayer = () => setView((now) => ({ ...now, player: true }));
  const openList = (list: Listing) => setView({ list });
  const back = () => {
    if (view.player) setView({ list: view.list });
    else if (view.list) setView({});
    else onClose();
  };
  // Before the reader's own Escape, which leaves the listening mode (reader.tsx). A sheet over it takes its own.
  const onEscape = useEffectEvent((e: KeyboardEvent) => {
    if (e.key !== "Escape" || e.defaultPrevented || document.querySelector("dialog[open]")) return;
    e.preventDefault();
    back();
  });
  useEffect(() => {
    document.addEventListener("keydown", onEscape);
    return () => document.removeEventListener("keydown", onEscape);
  }, []);
  /** What the button beside a name does away from the player: a picture starts only where it can be seen. */
  const toggle = () => {
    const watch = state.program.picture && !state.playing;
    radio.toggle();
    if (watch) openPlayer();
  };
  if (view.player) return <RadioScreen radio={radio} state={state} onBack={back} />;
  if (view.list) {
    return (
      <RadioList
        key={view.list}
        listing={view.list}
        radio={radio}
        state={state}
        toggle={toggle}
        openPlayer={openPlayer}
        onBack={back}
      />
    );
  }
  return (
    <Scene>
      <Header title={t("title")} onBack={back}>
        <button
          type="button"
          className="listen-round"
          aria-label={t("search")}
          title={t("search")}
          onClick={() => openList("search")}
        >
          <Search aria-hidden="true" />
        </button>
        <button
          type="button"
          className="listen-round"
          aria-label={t("favorites")}
          title={t("favorites")}
          onClick={() => openList("favorites")}
        >
          <Star fill="currentColor" aria-hidden="true" />
        </button>
      </Header>
      <div className="radio-scroll">
        <div className="radio-hub">
          <LastHeard state={state} toggle={toggle} open={openPlayer} />
          <div className="radio-cards">
            {radioSections.map((section) => (
              <SectionCard key={section} section={section} open={() => openList(section)} />
            ))}
          </div>
          <p className="radio-source">{t("source")}</p>
        </div>
      </div>
    </Scene>
  );
}

/** The station heard last, or the one from Saudi Arabia before any, large enough to start without looking for it. */
function LastHeard({
  state,
  toggle,
  open,
}: {
  state: RadioState;
  toggle: () => void;
  open: () => void;
}) {
  return (
    <div className="radio-hero" style={coloursOf(paletteOf(state.program.section))}>
      <HeardWords state={state} open={open} />
      <PlayButton state={state} toggle={toggle} />
    </div>
  );
}

/** A section in its own colour, with its sign in a shape of its own. */
function SectionCard({ section, open }: { section: RadioSection; open: () => void }) {
  const t = useTranslations("Radio");
  const note = useSectionNote();
  return (
    <button
      type="button"
      className="radio-card"
      style={coloursOf(paletteOf(section))}
      onClick={open}
    >
      <SectionBadge section={section} />
      <span>
        <span className="block font-semibold text-base">{t(`sections.${section}`)}</span>
        <span className="radio-note">{note(section)}</span>
      </span>
    </button>
  );
}
