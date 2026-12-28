/**
 * The answer of a question on its card, from the question to its marks. The words still to say stand under bars, one
 * for each line, and come out where they stood as the microphone hears them: nothing moves, and what was said a moment
 * ago is found where it was. The apps have the same card in `AnswerText.kt` (shared/ui); change both.
 */
import { Fragment, type RefObject, useEffect, useRef, useState } from "react";
import { formatNumber } from "@/lib/format";
import type { AnswerWords } from "./answer-take";

/** `hidden` is not said yet; `said` was heard in an exam, and stays under a bar in the colour of the voice. */
export type WordLook = "shown" | "hidden" | "said" | "fault" | "unheard";
const covered = (look?: WordLook) => look === "hidden" || look === "said";

/** The words that stand under one bar are one run: a bar for each word would tell how long each of them is. */
function runsOf(looks: WordLook[]) {
  const runs: { from: number; to: number; look: WordLook }[] = [];
  for (const [at, look] of looks.entries()) {
    const last = runs.at(-1);
    if (last && last.look === look && covered(look)) last.to = at + 1;
    else runs.push({ from: at, to: at + 1, look });
  }
  return runs;
}

export function AnswerText({
  words,
  looks,
  at,
  spot,
  short,
}: {
  words: AnswerWords;
  /** How each of the words on the card looks, from the first on. */
  looks: WordLook[];
  /** The place of the word heard last. */
  at?: number;
  /** The word to keep in sight: the one heard last, or the first that went wrong. */
  spot: { place?: number; ref: RefObject<HTMLSpanElement | null> };
  /** A long answer would push what can be done with it off the card. */
  short: boolean;
}) {
  const wordAt = (place: number) => {
    const number = words.endOf(place);
    return (
      <>
        {words.text(place)}
        {number !== undefined && (
          <>
            {"\u00a0"}
            <bdi>{formatNumber(number)}</bdi>
          </>
        )}
      </>
    );
  };
  return (
    <p className="hifz-ayah hifz-answer" data-short={short ? "" : undefined}>
      {runsOf(looks).map(({ from, to, look }) => {
        const inside = Array.from({ length: to - from }, (_, i) => from + i).map((place) => (
          <Fragment key={place}>
            {place > from && " "}
            {place === spot.place ? <span ref={spot.ref}>{wordAt(place)}</span> : wordAt(place)}
          </Fragment>
        ));
        return (
          <Fragment key={from}>
            {from > 0 && " "}
            {covered(look) ? (
              // Read aloud or copied, the words would be the answer.
              <span aria-hidden className="hifz-veil" data-said={look === "said" ? "" : undefined}>
                {inside}
              </span>
            ) : look === "fault" ? (
              <mark className="hifz-fault">{inside}</mark>
            ) : look === "unheard" ? (
              <span className="hifz-unheard">{inside}</span>
            ) : from === at ? (
              <span className="hifz-now">{inside}</span>
            ) : (
              inside
            )}
          </Fragment>
        );
      })}
    </p>
  );
}

/** How many lines after the one of the voice stay in sight. */
const LINES_AFTER = 2;
const SCROLL_KEYS = ["ArrowUp", "ArrowDown", "PageUp", "PageDown", "Home", "End"];
/** Beside what it scrolls: at the left of a page that is read from the right. */
const onScrollbar = ({ target, offsetX }: PointerEvent) =>
  target instanceof HTMLElement &&
  target.scrollHeight > target.clientHeight &&
  (offsetX < 0 || offsetX >= target.clientWidth);

/**
 * Keeps the word at [place] in sight, over the foot of the question. A reader who scrolls away is left where they went
 * until they ask to come back or the line is before them again: the take goes on meanwhile.
 */
export function useFollow(place: number | undefined, running: boolean) {
  const ref = useRef<HTMLSpanElement>(null);
  /** Whether the reader took the page in hand, sees the word, and has a finger on the page now. */
  const sight = useRef({ held: false, seen: true, touched: false });
  const [astray, setAstray] = useState(false);
  function look(now: Partial<typeof sight.current>) {
    Object.assign(sight.current, now);
    setAstray(sight.current.held && !sight.current.seen);
  }

  function reveal() {
    const word = ref.current;
    if (!word) return;
    const line = Number.parseFloat(getComputedStyle(word).lineHeight) || word.offsetHeight;
    word.style.scrollMarginBlock = `${line * 1.5}px ${footOver(word) + line * LINES_AFTER}px`;
    word.scrollIntoView({
      block: "nearest",
      behavior: matchMedia("(prefers-reduced-motion: reduce)").matches ? "instant" : "smooth",
    });
  }
  // biome-ignore lint/correctness/useExhaustiveDependencies: `look` has only a ref and a setter
  useEffect(() => {
    if (!running) return;
    const hold = () => look({ held: true });
    const press = ({ key, target }: KeyboardEvent) =>
      // On a button the space bar presses it.
      (SCROLL_KEYS.includes(key) || (key === " " && !(target instanceof HTMLButtonElement))) &&
      hold();
    const grab = (event: PointerEvent) => onScrollbar(event) && hold();
    const drag = () => look({ held: true, touched: true });
    const letGo = () => look({ touched: false });
    window.addEventListener("wheel", hold, { passive: true });
    window.addEventListener("touchmove", drag, { passive: true });
    window.addEventListener("touchend", letGo);
    window.addEventListener("touchcancel", letGo);
    window.addEventListener("pointerdown", grab);
    window.addEventListener("keydown", press);
    return () => {
      window.removeEventListener("wheel", hold);
      window.removeEventListener("touchmove", drag);
      window.removeEventListener("touchend", letGo);
      window.removeEventListener("touchcancel", letGo);
      window.removeEventListener("pointerdown", grab);
      window.removeEventListener("keydown", press);
      // Another part of the question begins: the page is the app's again.
      look({ held: false, seen: true, touched: false });
    };
  }, [running]);
  // biome-ignore lint/correctness/useExhaustiveDependencies: each word heard is another element to follow
  useEffect(() => {
    const word = ref.current;
    if (!word) return;
    const { held, seen, touched } = sight.current;
    // Never out of the hand of the reader.
    if (!touched && (!held || seen)) {
      look({ held: false });
      reveal();
    }
    if (!running) return;
    const observer = new IntersectionObserver(
      (entries) => look({ seen: entries.at(-1)?.isIntersecting ?? true }),
      { rootMargin: `0px 0px -${footOver(word)}px` },
    );
    observer.observe(word);
    return () => observer.disconnect();
  }, [place, running]);

  return {
    ref,
    astray: running && astray,
    comeBack: () => {
      look({ held: false });
      reveal();
    },
  };
}
export type Follow = ReturnType<typeof useFollow>;

/** How much of the window the foot of the question covers: nothing where it stands beside the card. */
function footOver(word: HTMLElement) {
  const foot = word.closest(".hifz-question")?.querySelector(".plan-foot");
  if (!foot || getComputedStyle(foot).position !== "sticky") return 0;
  const [side, card] = [
    foot.getBoundingClientRect(),
    word.closest(".hifz-paper")?.getBoundingClientRect(),
  ];
  return card && side.left < card.right && side.right > card.left ? innerHeight - side.top : 0;
}
