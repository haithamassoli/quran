/**
 * An 8 kHz, 8-bit silent WAV: 8000 samples a second. The real media element plays it and fires its events, without
 * external traffic.
 */
export function silentClip(samples: number) {
  const clip = Buffer.alloc(44 + samples);
  clip.write("RIFF");
  clip.writeUInt32LE(clip.length - 8, 4);
  clip.write("WAVEfmt ", 8);
  clip.writeUInt32LE(16, 16);
  clip.writeUInt16LE(1, 20);
  clip.writeUInt16LE(1, 22);
  clip.writeUInt32LE(8000, 24);
  clip.writeUInt32LE(8000, 28);
  clip.writeUInt16LE(1, 32);
  clip.writeUInt16LE(8, 34);
  clip.write("data", 36);
  clip.writeUInt32LE(samples, 40);
  clip.fill(128, 44);
  return clip;
}

/** The answer of a host of recordings: such a clip, open to every site. */
export const silence = (samples: number) => ({
  contentType: "audio/wav",
  headers: { "Access-Control-Allow-Origin": "*" },
  body: silentClip(samples),
});

/** A silent MP3 of [frames] frames, 38 a second: what a browser plays while it arrives, which it does with no WAV. */
export function silentMp3(frames: number) {
  // MPEG-1 Layer III, 128 kbps, 44.1 kHz, mono, and nothing in it.
  const frame = Buffer.alloc(417);
  frame.writeUInt32BE(0xfffb90c4);
  return Buffer.concat(Array.from({ length: frames }, () => frame));
}
