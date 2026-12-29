import { Check, ChevronRight, CircleHelp, Minus, Star, X } from "lucide-react";
import type { ReactNode } from "react";
import { formatNumber } from "@/lib/format";
import { Segmented } from "../segmented";
import type { Grade, Strength } from "./model";
import { grades } from "./model";
import "../plan.css";

/** Points to where a row leads. */
export const Lead = () => (
  <ChevronRight className="size-5 shrink-0 text-muted-foreground rtl:rotate-180" aria-hidden />
);

/** The name of a card, and under it what it leads to or how it stands. */
export const Lines = ({ title, detail }: { title: ReactNode; detail?: ReactNode }) => (
  <span className="min-w-0 flex-1">
    <span className="block font-semibold">{title}</span>
    {detail != null && <span className="block text-sm text-muted-foreground">{detail}</span>}
  </span>
);

export function Section({
  title,
  action,
  children,
}: {
  title: string;
  /** At the other end of the title. */
  action?: ReactNode;
  children: ReactNode;
}) {
  const heading = (
    <h3 className={`px-1 text-sm font-medium text-muted-foreground ${action ? "" : "mb-1.5"}`}>
      {title}
    </h3>
  );
  return (
    <section>
      {action ? (
        <div className="flex items-center justify-between gap-2">
          {heading}
          {action}
        </div>
      ) : (
        heading
      )}
      {children}
    </section>
  );
}

/** Rows that read as one list: cards a hair apart, only the outer corners fully round. */
export const Rows = ({ children }: { children: ReactNode }) => (
  <div className="plan-rows">{children}</div>
);

export function Row({
  title,
  detail,
  start,
  end,
  onClick,
}: {
  title: ReactNode;
  detail?: ReactNode;
  start?: ReactNode;
  end?: ReactNode;
  onClick?: () => void;
}) {
  const inside = (
    <>
      {start}
      <span className="min-w-0 flex-1">
        <span className="block font-medium">{title}</span>
        {detail && <span className="block text-sm text-muted-foreground">{detail}</span>}
      </span>
      {end}
    </>
  );
  return onClick ? (
    <button type="button" className="hifz-row" onClick={onClick}>
      {inside}
    </button>
  ) : (
    <div className="hifz-row">{inside}</div>
  );
}

/** The sign of a strength, so that its colour is never the only one. */
export function StrengthIcon({ strength }: { strength: Strength }) {
  if (strength === "strong") return <Check aria-hidden strokeWidth={3} />;
  if (strength === "fair") return <Minus aria-hidden strokeWidth={3} />;
  if (strength === "lost") return <X aria-hidden strokeWidth={3} />;
  if (strength === "untested") return <CircleHelp aria-hidden />;
  return <b aria-hidden>!</b>;
}

/** One of several, each in the colour of what it says. */
export function Choices<T extends string>({
  label,
  choices,
  value,
  onChange,
  className = "",
  hideLabel,
}: {
  label: string;
  choices: readonly { value: T; label: string }[];
  value: T | undefined;
  onChange: (value: T) => void;
  className?: string;
  hideLabel?: boolean;
}) {
  return (
    <fieldset>
      <legend className={hideLabel ? "sr-only" : "mb-2 px-1 font-semibold"}>{label}</legend>
      <div className={`hifz-choices ${className}`}>
        {choices.map((choice) => (
          <button
            key={choice.value}
            type="button"
            data-strength={choice.value}
            aria-pressed={choice.value === value}
            onClick={() => onChange(choice.value)}
          >
            {choice.label}
          </button>
        ))}
      </div>
    </fieldset>
  );
}

/** «كيف كان تسميعك؟»: the four grades a reader gives themselves. */
export function GradeChoice({
  label,
  name,
  value,
  best = "strong",
  onChange,
  hideLabel,
}: {
  label: string;
  name: (grade: Grade) => string;
  value?: Grade;
  /** The best there is to choose, after a hint. */
  best?: Grade;
  onChange: (grade: Grade) => void;
  hideLabel?: boolean;
}) {
  return (
    <Choices
      className="grades"
      label={label}
      hideLabel={hideLabel}
      choices={grades
        .slice(grades.indexOf(best))
        .map((grade) => ({ value: grade, label: name(grade) }))}
      value={value}
      onChange={onChange}
    />
  );
}

/** Choices that stand apart, one or several of them [chosen]: a tick says so besides the colour. */
export function Picks<T extends string | number>({
  label,
  choices,
  chosen,
  onPick,
}: {
  label: string;
  choices: readonly { value: T; label: string }[];
  chosen: (value: T) => boolean;
  onPick: (value: T) => void;
}) {
  return (
    <fieldset className="flex flex-wrap gap-2">
      <legend className="sr-only">{label}</legend>
      {choices.map(({ value, label }) => (
        <button
          key={value}
          type="button"
          className="hifz-pick"
          aria-pressed={chosen(value)}
          onClick={() => onPick(value)}
        >
          {chosen(value) && <Check aria-hidden />}
          {label}
        </button>
      ))}
    </fieldset>
  );
}

/** A choice among a few numbers, by the [name] each has. */
export function Numbers({
  label,
  value,
  choices,
  name = formatNumber,
  onChange,
}: {
  label: string;
  value: number;
  choices: readonly number[];
  name?: (value: number) => string;
  onChange: (value: number) => void;
}) {
  return (
    <Segmented
      label={label}
      value={String(value)}
      choices={choices.map((choice) => ({ value: String(choice), label: name(choice) }))}
      onChange={(choice) => onChange(Number(choice))}
    />
  );
}

/**
 * How much of the day is done, or the sign of «حفظي» before any is: a zero in this font is a small dot. [hidden]: the arc
 * alone, for a reader the counts trouble.
 */
export function Ring({
  done,
  total,
  label,
  hidden,
}: {
  done: number;
  total: number;
  label: string;
  hidden: boolean;
}) {
  const around = 2 * Math.PI * 44;
  return (
    <svg viewBox="0 0 104 104" className="hifz-ring" role="img" aria-label={label}>
      <circle cx="52" cy="52" r="44" className="track" />
      {done > 0 && (
        <circle
          cx="52"
          cy="52"
          r="44"
          className="arc"
          strokeDasharray={`${(around * done) / total} ${around}`}
          transform="rotate(-90 52 52)"
        />
      )}
      {!hidden &&
        (done > 0 ? (
          <text x="52" y="60" textAnchor="middle">
            {`${formatNumber(done)}/${formatNumber(total)}`}
          </text>
        ) : (
          <Star x="36" y="36" width="32" height="32" />
        ))}
    </svg>
  );
}
