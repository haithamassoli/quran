import { useCallback, useEffect, useRef } from "react";

/**
 * Docks the recitation ([dock] true) or ends the dock, [update] being the change of state: «استماع» of the toolbar
 * and the dock's play button are the one shape, which moves from one to the other. A copy of it flies between the
 * two places over the page (reader.css `.listen-ghost`) while the button it lands on waits under its place, unseen
 * but live: a tap reaches it during the flight, the dock's pause included, which a view transition of the document
 * would hold back for as long as it ran. Without motion, or when «استماع» is not on screen (the bars hidden, a wide
 * window's rails, a sheet over the page), the change happens in place.
 *
 * One flight at a time: the next change (a recitation ended as soon as it started), the reader leaving, either end
 * leaving the page, the bars hiding or the window changing its size stops the one under way, takes its copy away at
 * once and shows the real button where it is.
 */
export function useListenMorph() {
  const stop = useRef<() => void>(undefined);
  useEffect(() => () => stop.current?.(), []);
  return useCallback((dock: boolean, update: () => void) => {
    stop.current?.();
    stop.current = morphListen(dock, update);
  }, []);
}

/** Starts the flight of [useListenMorph], and returns what stops it, if it started. */
function morphListen(dock: boolean, update: () => void) {
  const fab = document.querySelector<HTMLElement>(".listen-fab");
  const from = dock ? fab : document.querySelector<HTMLElement>(".dock-play");
  const flies = !(
    matchMedia("(prefers-reduced-motion: reduce)").matches ||
    !fab ||
    !from ||
    // Docked already, or not yet: nothing moves.
    fab.hasAttribute("data-gone") === dock ||
    // The bars hidden: the toolbar is inert, out of sight.
    fab.parentElement?.closest("[inert]") ||
    document.querySelector("dialog[open]")
  );
  // The focus on what goes («استماع», or the dock with its «إنهاء التلاوة») goes to the button that comes, the same
  // control in its new place, rather than to nothing; with or without the flight.
  const focused = document.activeElement;
  const hands = dock ? focused === fab : Boolean(focused?.closest(".recitation-dock"));
  if (!fab || (!flies && !hands)) {
    update();
    return undefined;
  }
  let flight:
    | { ghost: HTMLElement; start: DOMRect; radius: string; animation?: Animation }
    | undefined;
  if (flies && from) {
    const start = from.getBoundingClientRect();
    const radius = getComputedStyle(from).borderRadius;
    // The play icon all the way, whichever button it leaves: the pause it may land on comes with the dock.
    const ghost = document.createElement("div");
    ghost.className = "listen-ghost";
    ghost.setAttribute("aria-hidden", "true");
    ghost.innerHTML = fab.innerHTML;
    Object.assign(ghost.style, box(start), { borderRadius: radius });
    document.body.append(ghost);
    flight = { ghost, start, radius };
  }
  update();
  // Where it lands: the dock's play button once it has mounted (its code may still be loading), or «استماع» once
  // it is back. The ghost holds its place meanwhile.
  const landing = () =>
    dock
      ? document.querySelector<HTMLElement>(".dock-play")
      : fab.isConnected && !fab.hasAttribute("data-gone")
        ? fab
        : null;
  let target: HTMLElement | undefined;
  let stopped = false;
  const stop = () => {
    if (stopped) return;
    stopped = true;
    observer.disconnect();
    clearTimeout(timer);
    removeEventListener("resize", stop);
    flight?.animation?.cancel();
    flight?.ghost.remove();
    if (target) reveal(target);
  };
  const look = () => {
    // Either end gone from the page (the dock closed under the flight, or the toolbar with a mode that has none),
    // or out of sight: the bars hid.
    if (
      !fab.isConnected ||
      (target && !target.isConnected) ||
      fab.parentElement?.closest("[inert]")
    )
      return stop();
    if (target) return;
    target = landing() ?? undefined;
    if (!target) return;
    clearTimeout(timer);
    // Unless it went somewhere of its own meanwhile.
    const now = document.activeElement;
    if (hands && (!now || now === document.body || now === fab))
      target.focus({ preventScroll: true });
    if (!flight) return stop();
    const end = dock ? settled(target) : restingFab(target);
    target.style.opacity = "0";
    flight.animation = flight.ghost.animate(
      [
        { ...box(flight.start), borderRadius: flight.radius },
        { ...box(end), borderRadius: getComputedStyle(target).borderRadius },
      ],
      { duration: 420, easing: "cubic-bezier(0.34, 1.32, 0.64, 1)", fill: "forwards" },
    );
    flight.animation.onfinish = stop;
  };
  const observer = new MutationObserver(look);
  observer.observe(document.body, {
    childList: true,
    subtree: true,
    attributeFilter: ["data-gone", "inert"],
  });
  // The window turned, or crossed into the rails: where the flight was going is not where its button is any more.
  addEventListener("resize", stop);
  // The dock's code took too long: the change has happened in place by then.
  const timer = setTimeout(stop, 1500);
  look();
  return stop;
}

/** Shows [button] at once where the ghost leaves it, not faded in by its own transition. */
function reveal(button: HTMLElement) {
  button.style.transition = "none";
  button.style.opacity = "";
  void button.offsetWidth;
  button.style.transition = "";
}

function box(rect: DOMRect) {
  return {
    left: `${rect.left}px`,
    top: `${rect.top}px`,
    width: `${rect.width}px`,
    height: `${rect.height}px`,
  };
}

/** Where the dock's play button will be once its row has settled in (reader.css `.settles` moves it a little). */
function settled(play: HTMLElement) {
  const rect = play.getBoundingClientRect();
  const row = play.closest(".reader-session");
  const shift = row ? new DOMMatrix(getComputedStyle(row).transform).m42 : 0;
  return new DOMRect(rect.left, rect.top - shift, rect.width, rect.height);
}

/** Where «استماع» will be once it has grown back: as tall as its row, at the row's left end. */
function restingFab(fab: HTMLElement) {
  const row = (fab.parentElement ?? fab).getBoundingClientRect();
  return new DOMRect(row.left, row.top, row.height, row.height);
}
