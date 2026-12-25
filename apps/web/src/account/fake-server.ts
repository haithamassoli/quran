/**
 * The exchange of packages/backend/convex/sync.ts in a few lines, for the tests of the web app (sync.test.ts and
 * e2e/account.spec.ts), with its two rules: a change is taken only from the row as it is, and a push answered once is
 * answered the same again.
 */
interface Row {
  rev: number;
  value: string | null;
}
interface Request {
  space: string;
  cursor: number;
  push?: { id: string; rows: { key: string; base: number; value?: string }[] };
}

export function fakeServer() {
  const kept = new Map<
    string,
    { rev: number; rows: Map<string, Row>; pushes: Map<string, object> }
  >();
  const pushes: string[] = [];
  const answer = async (parts: string[]) =>
    parts.map((part) => {
      const { space, cursor, push }: Request = JSON.parse(part);
      const own = kept.get(space) ?? { rev: 0, rows: new Map<string, Row>(), pushes: new Map() };
      kept.set(space, own);
      const accepted: Record<string, number> = { ...own.pushes.get(push?.id ?? "") };
      const again = push && own.pushes.has(push.id);
      for (const { key, base, value } of again ? [] : (push?.rows ?? [])) {
        if ((own.rows.get(key)?.rev ?? base) !== base) continue;
        own.rows.set(key, { rev: ++own.rev, value: value ?? null });
        accepted[key] = own.rev;
      }
      if (push) {
        own.pushes.set(push.id, accepted);
        pushes.push(push.id);
      }
      const refused =
        push?.rows.filter(({ key }) => !(key in accepted)).map(({ key }) => key) ?? [];
      const rows = [...own.rows]
        .filter(
          ([key, { rev }]) => (rev > cursor && accepted[key] !== rev) || refused.includes(key),
        )
        .map(([key, row]) => ({ key, ...row }));
      return JSON.stringify({ space, accepted, rows, cursor: own.rev, more: false });
    });
  const live = (space: string) =>
    [...(kept.get(space)?.rows ?? [])].flatMap(([key, { value }]) => (value === null ? [] : [key]));
  return { answer, live, pushes };
}
