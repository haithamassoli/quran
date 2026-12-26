import { type Mode, modes } from "./modes";

export function ModeIcon({ mode, className }: { mode: Mode; className?: string }) {
  const { icon: Icon, directional } = modes[mode];
  return (
    <Icon
      aria-hidden="true"
      className={`${directional ? "rtl:rotate-180" : ""} ${className ?? ""}`}
    />
  );
}
