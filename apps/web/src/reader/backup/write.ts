/**
 * Writes [values] to localStorage, `null` for a key to take away: all of them, or none when the browser refuses one.
 * Space is freed before any value grows, on the way back after a refusal too. Returns the keys that changed.
 */
export function writeAll(values: Record<string, string | null>): string[] {
  const before = Object.fromEntries(
    Object.keys(values).map((key) => [key, localStorage.getItem(key)]),
  );
  try {
    write(values);
  } catch (error) {
    write(before);
    throw error;
  }
  return Object.keys(values).filter((key) => values[key] !== before[key]);
}

function write(values: Record<string, string | null>) {
  const growing: [string, string][] = [];
  for (const [key, value] of Object.entries(values)) {
    const old = localStorage.getItem(key);
    if (value === old) continue;
    if (value === null) localStorage.removeItem(key);
    else if (old === null || value.length > old.length) growing.push([key, value]);
    else localStorage.setItem(key, value);
  }
  for (const [key, value] of growing) localStorage.setItem(key, value);
}
