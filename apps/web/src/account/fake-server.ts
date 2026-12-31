/**
 * The exchange of packages/backend/convex/sync.ts in a few lines, for the tests of the web app (sync.test.ts and
 * e2e/account.spec.ts), with its rules: a change is taken only from the row as it is, the last push of a device is
 * answered the same again, and a device that kept up with data that is gone starts over.
 */
interface Row {
  rev: number;
  value: string | null;
}
interface Request {
  space: string;
  cursor: number;
  epoch?: string;
  push?: { id: string; device: string; rows: { key: string; base: number; value?: string }[] };
}
interface Kept {
  epoch?: string;
  rev: number;
  rows: Map<string, Row>;
  /** The last push of each device, and what it was answered. */
  receipts: Map<string, { id: string; accepted: Record<string, number> }>;
}

export function fakeServer() {
  const kept = new Map<string, Kept>();
  const pushes: string[] = [];
  /** The spaces there is no more room in. */
  const full = new Set<string>();
  let epochs = 0;

  function take(own: Kept, push: NonNullable<Request["push"]>) {
    pushes.push(push.id);
    const before = own.receipts.get(push.device);
    if (before?.id === push.id) return before.accepted;
    own.epoch ??= `epoch-${epochs++}`;
    const accepted: Record<string, number> = {};
    for (const { key, base, value } of push.rows) {
      if ((own.rows.get(key)?.rev ?? base) !== base) continue;
      own.rows.set(key, { rev: ++own.rev, value: value ?? null });
      accepted[key] = own.rev;
    }
    own.receipts.set(push.device, { id: push.id, accepted });
    return accepted;
  }

  const answer = async (parts: string[]) =>
    parts.map((part) => {
      const { space, cursor, epoch, push }: Request = JSON.parse(part);
      const own: Kept = kept.get(space) ?? { rev: 0, rows: new Map(), receipts: new Map() };
      kept.set(space, own);
      if (own.epoch !== epoch && (epoch || cursor > 0))
        return JSON.stringify({ space, cursor: 0, more: true, epoch: own.epoch, restart: true });
      const limit = push && full.has(space) ? "full" : undefined;
      const taken = push && !limit ? push : undefined;
      const accepted = taken ? take(own, taken) : {};
      const refused = new Set(
        taken?.rows.map(({ key }) => key).filter((key) => !(key in accepted)),
      );
      const rows = [...own.rows]
        .filter(([key, { rev }]) => (rev > cursor && accepted[key] !== rev) || refused.has(key))
        .map(([key, row]) => ({ key, ...row }));
      const { rev, epoch: now } = own;
      return JSON.stringify({ space, accepted, rows, cursor: rev, epoch: now, limit });
    });
  const live = (space: string) =>
    [...(kept.get(space)?.rows ?? [])].flatMap(([key, { value }]) => (value === null ? [] : [key]));
  /** All of the account, with its revisions. */
  const rows = () =>
    [...kept].map(([space, { epoch, rev, rows }]) => ({ space, epoch, rev, rows: [...rows] }));
  return { answer, live, rows, pushes, full, wipe: () => kept.clear() };
}
