// Downloads outlive their sheets. Keep one stable snapshot per update so reopening
// a sheet can subscribe with useSyncExternalStore without restarting any work.
export function createStore<T>(initial: T) {
  let value = initial;
  const listeners = new Set<() => void>();
  function subscribe(listener: () => void) {
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  }
  function update(next: T) {
    value = next;
    for (const listener of listeners) listener();
  }
  return { subscribe, snapshot: () => value, update };
}
