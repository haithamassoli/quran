/**
 * One end of the shared range, «من» or «إلى»: its ayah number between a step back and a step on (native
 * `study/share/AyahStepper.kt`). Holding a step keeps stepping, so a long range does not take a click an ayah; the
 * keyboard repeats through the key's own repeat.
 */
import { Minus, Plus } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  type PointerEvent,
  type ReactNode,
  type Ref,
  type RefObject,
  useEffect,
  useId,
  useLayoutEffect,
  useRef,
} from "react";
import { formatNumber } from "@/lib/format";

/** A pause long enough for an ordinary click to step once, then the pace of a hold. */
const repeatAfter = 400;
const repeatEvery = 70;

interface Props {
  label: string;
  value: number;
  count: number;
  change: (ayah: number) => void;
}

export function AyahStepper({ label, value, count, change }: Props) {
  const t = useTranslations("Share");
  const id = useId();
  const less = useRef<HTMLButtonElement>(null);
  const more = useRef<HTMLButtonElement>(null);
  // A step that reaches the end of the surah is disabled under the focus: the focus goes to the other step, the one
  // that still moves, rather than to the sheet. Once the step is rendered: from a range of one ayah the other step
  // is disabled too until then.
  const handOver = useRef<RefObject<HTMLButtonElement | null>>(undefined);
  useLayoutEffect(() => {
    handOver.current?.current?.focus();
    handOver.current = undefined;
  });
  function go(n: number, from: typeof less, to: typeof less, end: boolean) {
    if (end && document.activeElement === from.current) handOver.current = to;
    change(n);
  }
  return (
    <div className="display-row flex min-h-16 items-center gap-2 bg-card ps-4 pe-2">
      <span className="flex-1" id={id}>
        {label}
      </span>
      {/* Each end names itself: two steppers sit one over the other, and their buttons must not share a name. */}
      <RepeatingStep
        ref={less}
        label={t("previousAyah", { end: label })}
        enabled={value > 1}
        step={() => go(value - 1, less, more, value - 1 <= 1)}
      >
        <Minus aria-hidden="true" />
      </RepeatingStep>
      <output
        aria-labelledby={id}
        aria-live="polite"
        className="min-w-12 text-center font-semibold text-lg tabular-nums"
      >
        {formatNumber(value)}
      </output>
      <RepeatingStep
        ref={more}
        label={t("nextAyah", { end: label })}
        enabled={value < count}
        step={() => go(value + 1, more, less, value + 1 >= count)}
      >
        <Plus aria-hidden="true" />
      </RepeatingStep>
    </div>
  );
}

function RepeatingStep({
  ref,
  label,
  enabled,
  step,
  children,
}: {
  ref: Ref<HTMLButtonElement>;
  label: string;
  enabled: boolean;
  step: () => void;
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
      className="icon-btn tonal"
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
