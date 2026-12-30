import { type Mode, modes } from "./modes";

export function ModeIcon({ mode, className }: { mode: Mode; className?: string }) {
  const { icon: Icon } = modes[mode];
  return <Icon aria-hidden="true" className={className} />;
}
