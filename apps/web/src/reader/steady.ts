import { useLayoutEffect, useRef, useState } from "react";

/**
 * [actions] as functions that stay the same ones, each doing what the last render gave under its name: for a memoized
 * component that costs a lot to draw (mushaf.tsx), which would be drawn again for every new function, in an owner that
 * makes new ones each time something else changes (reader.tsx). React's `useEffectEvent` cannot stand in: what it gives
 * is for effects alone and may not be handed to another component. Data that is drawn is no action: it has to change
 * for the component to see it.
 */
export function useSteady<T extends Record<string, (...given: never[]) => void>>(actions: T): T {
  const latest = useRef(actions);
  useLayoutEffect(() => {
    latest.current = actions;
  });
  const [steady] = useState(
    () =>
      Object.fromEntries(
        Object.keys(actions).map((name) => [
          name,
          (...given: never[]) => latest.current[name]?.(...given),
        ]),
      ) as T,
  );
  return steady;
}
