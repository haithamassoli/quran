/**
 * The recitation in the system's media controls (Media Session): the lock screen, the notification, the browser's
 * own player and headphone buttons. As on the phones, the title is «سورة …», the artist the reciter and the cover
 * the surah's square artwork (artwork.tsx), and previous and next skip whole surahs. Seeking backward and forward,
 * where a browser offers them, step one ayah.
 *
 * The reader connects it beside `Player.connect`, while a recitation is under way (docked or on the listening screen).
 * Play, pause and the surah buttons belong to `Player.connect`, which clears them itself when the recitation ends, so
 * the system's controls cannot start a recitation the reader ended.
 */
import { createTranslator } from "next-intl";
import messages from "../../../messages/ar.json";
import type { Catalog } from "../types";
import { artworkImage } from "./artwork";
import type { Player } from "./player";
import { reciterName } from "./reciters";

const artworkSide = 512;
const t = createTranslator({ locale: "ar", messages, namespace: "Surah" });

function setAction(action: MediaSessionAction, handler: MediaSessionActionHandler | null) {
  try {
    navigator.mediaSession.setActionHandler(action, handler);
  } catch {
    // A browser may support play and pause but not every other action.
  }
}

/**
 * Shows [player]'s recitation in the system's media controls until the returned function is called. Does nothing
 * where the browser has no Media Session.
 */
export function connectMediaSession(player: Player, catalog: Catalog): () => void {
  if (typeof navigator === "undefined" || !navigator.mediaSession) return () => {};
  const session = navigator.mediaSession;
  let shown = "";
  let disposed = false;
  const describe = () => {
    const { surah, reader, phase } = player.snapshot();
    session.playbackState = phase === "playing" || phase === "loading" ? "playing" : "paused";
    const key = `${surah}:${reader}`;
    if (key === shown || typeof MediaMetadata === "undefined") return;
    shown = key;
    const name = catalog.surahs[surah - 1]?.name ?? "";
    const metadata = {
      title: t("name", { name }),
      artist: reciterName(reader),
    };
    session.metadata = new MediaMetadata(metadata);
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
