/**
 * The recitation in the system's media controls (Media Session): the lock screen, the notification, the browser's
 * own player and headphone buttons. As on the phones, the title is «سورة …», the artist the reciter and the cover
 * the surah's square artwork (artwork.tsx), and previous and next skip whole surahs, or go to the excerpt beside the
 * one heard. Seeking backward and forward, where a browser offers them, step one ayah.
 *
 * The reader connects it beside `Player.connect`, while a recitation is under way (docked or on the listening screen).
 * Play, pause and the surah buttons belong to `Player.connect`, which clears them itself when the recitation ends, so
 * the system's controls cannot start a recitation the reader ended.
 */
import { titleWaits } from "../surah-title";
import type { Catalog } from "../types";
import { artworkImage } from "./artwork";
import { heardVoice, type Player } from "./player";

const artworkSide = 512;

function setAction(action: MediaSessionAction, handler: MediaSessionActionHandler | null) {
  try {
    navigator.mediaSession.setActionHandler(action, handler);
  } catch {
    // A browser may support play and pause but not every other action.
  }
}

/**
 * Shows [player]'s recitation in the system's media controls until the returned function is called, under the title
 * [titleOf] makes of a surah's name. Does nothing where the browser has no Media Session.
 */
export function connectMediaSession(
  player: Player,
  catalog: Catalog,
  titleOf: (surah: string) => string,
): () => void {
  if (!navigator.mediaSession) return () => {};
  const session = navigator.mediaSession;
  let shown = "";
  /** Whether the cover of what is [shown] was asked for. */
  let covered = false;
  let disposed = false;
  const describe = () => {
    const state = player.snapshot();
    const { surah, reader, excerpt, phase } = state;
    session.playbackState = phase === "playing" || phase === "loading" ? "playing" : "paused";
    const key = `${surah}:${excerpt?.info.id ?? reader}`;
    if ((key === shown && covered) || typeof MediaMetadata === "undefined") return;
    const metadata = {
      title: titleOf(catalog.surahs[surah - 1]?.name ?? ""),
      artist: heardVoice(state)?.name ?? "",
    };
    if (key !== shown) {
      shown = key;
      covered = false;
      session.metadata = new MediaMetadata(metadata);
    }
    // On a slow link the font of the cover would hold up the sound the reader waits for: it is asked for after that.
    if (phase !== "playing" && titleWaits(catalog, surah)) return;
    covered = true;
    // The cover follows when it is drawn; a newer surah's metadata must not be overwritten by an older cover.
    void artworkImage(catalog, surah, artworkSide).then(
      (src) => {
        if (disposed || shown !== key) return;
        session.metadata = new MediaMetadata({
          ...metadata,
          artwork: [{ src, sizes: `${artworkSide}x${artworkSide}`, type: "image/png" }],
        });
      },
      () => {},
    );
  };
  setAction("seekbackward", () => player.skip(-1));
  setAction("seekforward", () => player.skip(1));
  describe();
  const unsubscribe = player.subscribe(describe);
  return () => {
    disposed = true;
    unsubscribe();
    setAction("seekbackward", null);
    setAction("seekforward", null);
  };
}
