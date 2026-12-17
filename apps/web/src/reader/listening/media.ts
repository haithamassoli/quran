/**
 * The recitation in the system's media controls (Media Session): the lock screen, the notification, the browser's
 * own player and headphone buttons. As on the phones, the title is «سورة …», the artist the reciter and the cover
 * the surah's square artwork (artwork.tsx), and previous and next skip whole surahs. Seeking backward and forward,
 * where a browser offers them, step one ayah.
 *
 * Both the listening screen and the reader's dock may connect the same player at once; the session is set up by the
 * first and left by the last. Play, pause and the surah buttons stay bound when the last one leaves: they belong to
 * `Player.connect`, which the reader holds for its whole life and which clears them itself.
 */
import messages from "../../../messages/ar.json";
import type { Catalog } from "../types";
import { artworkImage } from "./artwork";
import type { Player } from "./player";
import { listReciters } from "./reciters";

const artworkSide = 512;
const connections = new WeakMap<Player, { count: number; leave: () => void }>();

function setAction(action: MediaSessionAction, handler: MediaSessionActionHandler | null) {
  try {
    navigator.mediaSession.setActionHandler(action, handler);
  } catch {
    // A browser may support play and pause but not every other action.
  }
}

function connect(player: Player, catalog: Catalog) {
  const session = navigator.mediaSession;
  const names = new Map(listReciters().map(({ id, name }) => [id, name]));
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
      title: messages.Surah.name.replace("{name}", name),
      artist: names.get(reader) ?? "",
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
  const surahs = catalog.surahs.length;
  const actions: [MediaSessionAction, MediaSessionActionHandler][] = [
    ["play", () => player.play()],
    ["pause", () => player.pause()],
    [
      "previoustrack",
      () => {
        const { surah } = player.snapshot();
        if (surah > 1) player.tune(surah - 1);
      },
    ],
    [
      "nexttrack",
      () => {
        const { surah } = player.snapshot();
        if (surah < surahs) player.tune(surah + 1);
      },
    ],
    ["seekbackward", () => player.skip(-1)],
    ["seekforward", () => player.skip(1)],
  ];
  for (const [action, handler] of actions) setAction(action, handler);
  describe();
  const unsubscribe = player.subscribe(describe);
  return () => {
    disposed = true;
    unsubscribe();
    setAction("seekbackward", null);
    setAction("seekforward", null);
  };
}

/**
 * Shows [player]'s recitation in the system's media controls until the returned function is called. Does nothing
 * where the browser has no Media Session.
 */
export function connectMediaSession(player: Player, catalog: Catalog): () => void {
  if (typeof navigator === "undefined" || !navigator.mediaSession) return () => {};
  const existing = connections.get(player);
  if (existing) existing.count++;
  else connections.set(player, { count: 1, leave: connect(player, catalog) });
  let left = false;
  return () => {
    if (left) return;
    left = true;
    const connection = connections.get(player);
    if (!connection) return;
    connection.count--;
    if (connection.count === 0) {
      connections.delete(player);
      connection.leave();
    }
  };
}
