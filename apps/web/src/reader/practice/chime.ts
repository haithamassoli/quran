/**
 * Whether a vibration would be felt: Safari and Firefox have none, and Chrome offers it on a computer too, where it
 * does nothing.
 */
export const canVibrate = () =>
  "vibrate" in navigator && matchMedia("(any-pointer: coarse)").matches;

/**
 * What a take says of a mistake. The tones are far from a voice, so the open microphone does not take them for one, and
 * the vibrations are short.
 */
export function createChime() {
  let context: AudioContext | undefined;
  return {
    /** Browsers let a page make sound only from a tap, so the context is opened by the one that starts the take. */
    prepare() {
      context ??= new AudioContext();
    },
    /** «وضع المعلّم» stops: two short tones, and with [vibrate] two vibrations. */
    stop(vibrate: boolean) {
      if (vibrate) navigator.vibrate?.([120, 90, 120]);
      if (!context) return;
      const start = context.currentTime;
      for (const [frequency, at, length] of [
        [880, 0, 0.12],
        [660, 0.17, 0.2],
      ] as const) {
        const tone = new OscillatorNode(context, { frequency });
        const volume = new GainNode(context, { gain: 0.4 });
        volume.gain.setValueAtTime(0.4, start + at);
        volume.gain.linearRampToValueAtTime(0, start + at + length);
        tone.connect(volume).connect(context.destination);
        tone.start(start + at);
        tone.stop(start + at + length);
      }
    },
    /** A mistake the take goes on after: one vibration, shorter than either of the teacher's. */
    nudge() {
      navigator.vibrate?.(80);
    },
    close() {
      void context?.close();
      context = undefined;
    },
  };
}
