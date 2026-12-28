/**
 * A question put off to the end of the test: it is asked once more after the others, and cannot be put off again. The
 * apps have the same rules in `HifzTestRun.kt`, and the swipe in `PostponeSwipe.kt` (shared/ui); change both.
 */
import { History } from "lucide-react";
import { useTranslations } from "next-intl";
import { type PointerEvent, type ReactNode, useRef } from "react";
import type { Question } from "./model";

/** The questions of a test; the last [postponed] of them were put off, those come to since included. */
export interface Deck {
  questions: Question[];
  postponed: number;
  /** The one before this question was put off a moment ago, and can be taken back. */
  fresh?: boolean;
}

/** The questions put off that have no answer yet, after [answered] of them all. */
export const waiting = ({ questions, postponed }: Deck, answered: number) =>
  Math.min(postponed, questions.length - answered);
export const returned = (deck: Deck, answered: number) =>
  answered < deck.questions.length && waiting(deck, answered) === deck.questions.length - answered;
export const postponable = (deck: Deck, answered: number) =>
  !returned(deck, answered) && deck.questions.length - answered > 1;

/** The question now is asked after all the others. */
export function postpone(deck: Deck, answered: number): Deck {
  if (!postponable(deck, answered)) return deck;
  const { questions } = deck;
  return {
    questions: [
      ...questions.slice(0, answered),
      ...questions.slice(answered + 1),
      ...questions.slice(answered, answered + 1),
    ],
    postponed: waiting(deck, answered) + 1,
    fresh: true,
  };
}
/** The one put off last is asked now. */
export function takeBack(deck: Deck, answered: number): Deck {
  if (!deck.fresh) return deck;
  const { questions } = deck;
  return {
    questions: [
      ...questions.slice(0, answered),
      ...questions.slice(-1),
      ...questions.slice(answered, -1),
    ],
    postponed: waiting(deck, answered) - 1,
  };
}

/** Of the width of the card: farther than a finger strays while it scrolls. */
const FAR_ENOUGH = 0.35;
/** Pixels before a touch is a swipe, and not a tap or a scroll. */
const SLOP = 10;

/**
 * What a finger swipes away to the end of the test, to the right as the pages are turned. A mouse selects text there
 * and has the button in the foot, which is also for who does not know the swipe or cannot make it.
 */
export function PostponeSwipe({
  postpone,
  children,
}: {
  postpone?: () => void;
  children: ReactNode;
}) {
  const t = useTranslations("Hifz");
  const box = useRef<HTMLDivElement>(null);
  const from = useRef<{ id: number; x: number; y: number; moving: boolean }>(undefined);
  function move(x: number) {
    const element = box.current;
    if (!element) return;
    element.toggleAttribute("data-moved", x > 0);
    element.style.setProperty("--moved", `${x}px`);
  }
  function drag(event: PointerEvent) {
    const start = from.current;
    if (start?.id !== event.pointerId) return;
    const [dx, dy] = [event.clientX - start.x, event.clientY - start.y];
    if (!start.moving) {
      if (Math.abs(dx) < SLOP && Math.abs(dy) < SLOP) return;
      if (dx < Math.abs(dy)) {
        from.current = undefined;
        return;
      }
      start.moving = true;
      box.current?.setPointerCapture(event.pointerId);
    }
    move(Math.max(0, dx));
  }
  function end(event: PointerEvent, cancelled: boolean) {
    const start = from.current;
    if (start?.id !== event.pointerId) return;
    from.current = undefined;
    if (!start.moving) return;
    const far = event.clientX - start.x >= (box.current?.offsetWidth ?? 0) * FAR_ENOUGH;
    move(0);
    if (far && !cancelled) postpone?.();
  }
  return (
    <div
      ref={box}
      className="hifz-question-main"
      data-swipes={postpone ? "" : undefined}
      onPointerDown={({ pointerId: id, pointerType, isPrimary, clientX: x, clientY: y }) => {
        if (postpone && isPrimary && pointerType !== "mouse")
          from.current = { id, x, y, moving: false };
        // Two fingers enlarge the page.
        else if (from.current) {
          from.current = undefined;
          move(0);
        }
      }}
      onPointerMove={drag}
      onPointerUp={(event) => end(event, false)}
      onPointerCancel={(event) => end(event, true)}
    >
      <div className="hifz-behind" aria-hidden>
        <History />
        {t("postpone")}
      </div>
      <div className="hifz-swiped">{children}</div>
    </div>
  );
}
