import { type PointerEvent, type ReactNode, type Ref, useEffect, useRef } from "react";

/** A pause long enough for an ordinary click to step once, then the pace of a hold. */
const repeatAfter = 400;
const repeatEvery = 70;

/** A step back or on through the ayahs: holding it keeps stepping, so a long way does not take a click an ayah. */
export function RepeatingStep({
  ref,
  label,
  enabled,
  step,
  className = "icon-btn tonal",
  children,
}: {
  ref?: Ref<HTMLButtonElement>;
  label: string;
  enabled: boolean;
  step: () => void;
  className?: string;
  children: ReactNode;
}) {
  // The latest step, so that a hold steps from the value it reached rather than the one it started on.
  const current = useRef(step);
  const live = useRef(enabled);
  useEffect(() => {
    current.current = step;
    live.current = enabled;
  });
  const timer = useRef(0);
  const repeated = useRef(false);
  const stop = () => {
    clearTimeout(timer.current);
    clearInterval(timer.current);
  };
  useEffect(
    () => () => {
      clearTimeout(timer.current);
      clearInterval(timer.current);
    },
    [],
  );
  function hold(e: PointerEvent) {
    if (e.button !== 0) return;
    repeated.current = false;
    stop();
    timer.current = window.setTimeout(() => {
      timer.current = window.setInterval(() => {
        if (!live.current) return stop();
        repeated.current = true;
        current.current();
      }, repeatEvery);
    }, repeatAfter);
  }
  return (
    <button
      ref={ref}
      type="button"
      className={className}
      aria-label={label}
      title={label}
      disabled={!enabled}
      onPointerDown={hold}
      onPointerUp={stop}
      onPointerLeave={stop}
      onPointerCancel={stop}
      onContextMenu={(e) => e.preventDefault()}
      onClick={() => {
        // The release that ends a hold is not one more step.
        if (!repeated.current) current.current();
        repeated.current = false;
      }}
    >
      {children}
    </button>
  );
}
