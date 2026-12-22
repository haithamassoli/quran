/**
 * The scenes behind the listening screen (native `designsystem/NightSky.kt`). They are quiet on purpose: soft light
 * and at most a faint pattern, never a picture that competes with the ayah, and dark enough everywhere for the pearl
 * text and controls drawn on them, in every theme of the app.
 *
 * - `surah` («ألوان السورة», the default): the surah's palette, lit from the upper corner by its middle colour and
 *   from the side by a breath of its accent, with the artwork's star pattern barely there. Its colours are the
 *   screen's registered custom properties, so they move into the next surah's (listening.css).
 * - `sky` («السماء»): the colours of the hour, from fajr to the night, darkened so that noon stays a calm blue, with
 *   the horizon as a glow from below and stars after sunset. The hour comes from `listeningSky` of shared/core:
 *   approximate prayer times for the time zone's reference city, without asking for the location. Thin clouds in the
 *   horizon's colour pass over it.
 * - `pattern` («الزخرفة»): a faint gold eight-pointed star pattern on deep green.
 * - `ink` («الحبر»): almost black, and always still.
 *
 * While the voice is heard the screen's scene lives: its lights wander, its clouds pass and its stars twinkle, slowly
 * enough to be felt rather than watched. A pause stops it where it is; reduced motion and the thumbnails keep it still.
 * What moves is an element of its own that only `translate`, `transform` or `opacity` animate, which a browser can do
 * without painting the screen again.
 *
 * The gradients and the motion are in listening.css (`.listen-backdrop[data-scene]`); this file gives the sky its
 * colours of the hour and places the lights, the clouds and the stars.
 */
import { type CSSProperties, useEffect, useState } from "react";
import { listeningSky } from "@/lib/quran";
import { recall, remember } from "../settings";
import { mix } from "./palettes";

export const scenes = ["surah", "sky", "pattern", "ink"] as const;
export type Scene = (typeof scenes)[number];

const sceneKey = "listening-scene";

/** The saved background. The former «الشفق القطبي» and «الكثبان» open as «ألوان السورة». */
export function savedScene(): Scene {
  const saved = recall(sceneKey);
  return scenes.find((scene) => scene === saved) ?? "surah";
}

export function saveScene(scene: Scene) {
  remember(sceneKey, scene);
}

const deepInk = "#101929";

// Zenith, middle sky, horizon and how much of the night it is: fajr, sunrise, noon, asr, sunset, isha, midnight,
// then the same dawn again for a continuous seam.
type Light = readonly [string, string, string, number];
const dawn: Light = ["#191f44", "#493f71", "#ea9187", 0.65];
const daylight: readonly Light[] = [
  dawn,
  ["#273657", "#8d5262", "#ffc280", 0],
  ["#12375a", "#136589", "#86ebe7", 0],
  ["#193d54", "#306c76", "#ffd9a0", 0],
  ["#231d41", "#74405c", "#ff9864", 0],
  ["#090f29", "#273364", "#967ac0", 1],
  ["#050d20", "#142d4a", "#398aa1", 1],
  dawn,
];

function skyTime() {
  const now = new Date();
  const day =
    (Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) -
      Date.UTC(now.getFullYear(), 0, 0)) /
    86400000;
  return listeningSky(
    Intl.DateTimeFormat().resolvedOptions().timeZone,
    -now.getTimezoneOffset(),
    day,
    now.getHours() * 60 + now.getMinutes(),
  );
}

/** The phase of the day, 0 (fajr) to 7, updated every minute and when the page comes back. */
export function useSky() {
  const [time, set] = useState(skyTime);
  useEffect(() => {
    const update = () => set(skyTime());
    const timer = window.setInterval(update, 60000);
    document.addEventListener("visibilitychange", update);
    return () => {
      clearInterval(timer);
      document.removeEventListener("visibilitychange", update);
    };
  }, []);
  return time;
}

/** The sky at [phase], interpolated between its two neighbouring hours. */
export function skyAt(phase: number) {
  const segment = Math.min(daylight.length - 2, Math.max(0, Math.floor(phase)));
  const amount = Math.min(1, Math.max(0, phase - segment));
  const a = daylight[segment] as Light;
  const b = daylight[segment + 1] as Light;
  const zenith = mix(mix(a[0], b[0], amount), deepInk, 0.3);
  return {
    zenith,
    sky: mix(mix(a[1], b[1], amount), deepInk, 0.35),
    floor: mix(zenith, "#000000", 0.4),
    horizon: mix(a[2], b[2], amount),
    night: a[3] + (b[3] - a[3]) * amount,
  };
}

/** The custom properties the sky scene paints with (listening.css). */
function skyStyle(phase: number): CSSProperties {
  const { zenith, sky, floor, horizon, night } = skyAt(phase);
  return {
    "--sky-zenith": zenith,
    "--sky-middle": sky,
    "--sky-floor": floor,
    "--sky-horizon": horizon,
    "--sky-cloud": mix(horizon, "#fff7de", 0.4),
    "--sky-clouds": 1 - 0.55 * night,
  } as CSSProperties;
}

// A fixed layout keeps the stars where they are while the sky changes colour.
const stars = Array.from({ length: 64 }, (_, i) => {
  const brightness = ((i * 0.6180339) % 1) * 0.9 + 0.1;
  return {
    x: (i * 67.315) % 100,
    y: (i * i * 0.113 + i * 12.345) % 55,
    radius: 0.25 + brightness * 0.8,
    opacity: brightness * 0.8,
  };
});
/** The stars twinkle in four groups, each at its own pace: sixty-four animations would cost more than they show. */
const constellations = [0, 1, 2, 3].map((group) => stars.filter((_, i) => i % 4 === group));

// As native `Clouds`: how far along its way each starts, its height and its reach to either side in hundredths, and
// the seconds one crossing takes.
const clouds = [
  { at: 0.3, y: 10, reach: 24, seconds: 170 },
  { at: 0.78, y: 21, reach: 30, seconds: 260 },
  { at: 0.12, y: 35, reach: 20, seconds: 130 },
  { at: 0.55, y: 46, reach: 27, seconds: 210 },
];

/** The lights of each scene that wander: listening.css paints and moves them. */
const lights: Partial<Record<Scene, readonly string[]>> = {
  surah: ["mid", "accent"],
  pattern: ["lamp"],
};

/**
 * The scene filling its box: the whole screen, or a thumbnail in «خلفية الاستماع». Decoration only.
 */
export function Backdrop({
  scene,
  phase,
  className = "",
  style,
}: {
  scene: Scene;
  phase: number;
  className?: string;
  style?: CSSProperties;
}) {
  const night = scene === "sky" ? skyAt(phase).night : 0;
  return (
    <div
      className={`listen-backdrop ${className}`}
      data-scene={scene}
      style={scene === "sky" ? { ...skyStyle(phase), ...style } : style}
      aria-hidden="true"
    >
      {lights[scene]?.map((light) => (
        <span key={light} className="listen-light" data-light={light} />
      ))}
      {night > 0 && (
        <div className="listen-stars" style={{ opacity: night }}>
          {constellations.map((group) => (
            <svg
              key={group[0]?.x}
              className="listen-constellation"
              width="100%"
              height="100%"
              aria-hidden="true"
            >
              {group.map(({ x, y, radius, opacity }) => (
                <circle
                  key={`${x}-${y}`}
                  cx={`${x}%`}
                  cy={`${y}%`}
                  r={radius}
                  fill="#fff7de"
                  opacity={opacity}
                />
              ))}
            </svg>
          ))}
        </div>
      )}
      {scene === "sky" &&
        clouds.map(({ at, y, reach, seconds }) => (
          <span
            key={at}
            className="listen-cloud"
            style={
              {
                "--at": at,
                "--y": `${y}cqh`,
                "--reach": `${reach}cqmax`,
                "--crossing": `${seconds}s`,
              } as CSSProperties
            }
          />
        ))}
    </div>
  );
}
