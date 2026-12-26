/** The rows of a stored list that can be read; `whole` when that is all of them. */
export function readable<T>(
  text: string | null,
  valid: (row: T) => boolean,
): { rows: T[]; whole: boolean } {
  try {
    const stored = JSON.parse(text ?? "[]");
    const rows = Array.isArray(stored) ? stored.filter((row) => row && valid(row)) : [];
    return { rows, whole: Array.isArray(stored) && rows.length === stored.length };
  } catch {
    return { rows: [], whole: false };
  }
}
