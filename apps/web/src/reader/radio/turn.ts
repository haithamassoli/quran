/**
 * Which of the two lasting voices has the speaker and the system's media controls: «الإذاعة» from when it is played
 * until the recitation is, and the recitation otherwise (native `listening/PlaybackTurn.kt`).
 *
 * It is loaded with the reader, which lets go of the recitation for the radio and the other way round (reader.tsx); the
 * radio itself comes with its screen.
 */
export interface Radio {
  /** Shows it in the system's media controls until the returned function is called. */
  connect(): () => void;
  /** Something else is heard from now on: it lets go of its connection. */
  giveWay(): void;
}

let radio: Radio | undefined;
const listeners = new Set<() => void>();

function set(next: Radio | undefined) {
  if (radio === next) return;
  radio = next;
  for (const listener of listeners) listener();
}

export const radioTurn = {
  current: () => radio,
  subscribe: (listener: () => void) => {
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  },
  take: (next: Radio) => set(next),
  end: () => {
    radio?.giveWay();
    set(undefined);
  },
};
