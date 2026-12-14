import { type CSSProperties, useEffect, useState } from "react";

// Keep these two in step with the transitions of .ink in reader.css.
const HIDE_MS = 280;
const WORD_MS = 45;
const SWEEP_MS = 480;

/** How long word `index` of `count` waits for its turn. A whole page takes no longer than a long ayah. */
export function stagger(index: number, count: number) {
  return count < 2 ? 0 : Math.min(WORD_MS * index, (SWEEP_MS * index) / (count - 1));
}

/**
 * The turn of each word that just appeared or left, in milliseconds. Words come in the order they are recited and
 * leave from the last one, so hiding an ayah takes back the steps that showed it.
 */
export function turns(before: number[], after: number[]) {
  const was = new Set(before);
  const is = new Set(after);
  const coming = after.filter((key) => !was.has(key));
  const leaving = before.filter((key) => !is.has(key)).reverse();
  return new Map(
    [coming, leaving].flatMap((keys) =>
      keys.map((key, i) => [key, stagger(i, keys.length)] as const),
    ),
  );
}

/** The turns of the last change to `visible`, the keys of the words on show in page order. */
export function useTurns(visible: number[]) {
  const [last, set] = useState(() => ({ visible, turns: new Map<number, number>() }));
  // Adjusting state while rendering, not in an effect: the words need their turn in the render that moves them.
  if (last.visible.join() !== visible.join()) set({ visible, turns: turns(last.visible, visible) });
  return last.turns;
}

/**
 * The letters of one word while memorizing. A hidden word is not in the document at all, so nothing can read or
 * find it: it stays only for the moment it takes to fade out.
 */
export function WordInk({
  shown,
  wait,
  style,
}: {
  shown: boolean;
  wait: number;
  style: CSSProperties;
}) {
  const [mounted, setMounted] = useState(shown);
  // Already on the page when the page came: nothing for it to fade in from.
  const [still, setStill] = useState(shown);
  if (shown && !mounted) setMounted(true);
  useEffect(() => {
    if (shown) return;
    const timer = setTimeout(() => {
      setMounted(false);
      setStill(false);
    }, wait + HIDE_MS);
    return () => clearTimeout(timer);
  }, [shown, wait]);
  if (!shown && !mounted) return null;
  return (
    <span
      className="ink word-ink"
      data-leaving={shown ? undefined : ""}
      data-still={still ? "" : undefined}
      style={{ ...style, "--wait": `${wait}ms` } as CSSProperties}
    />
  );
}
