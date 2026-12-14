import { type CSSProperties, useEffect, useState } from "react";
import { listeningSky } from "@/lib/quran";

export const scenes = ["sky", "aurora", "dunes", "ink"] as const;
type Scene = (typeof scenes)[number];

// Zenith, middle sky and horizon at fajr, sunrise, noon, asr, sunset, isha and midnight.
const stops = [
  ["#191f44", "#493f71", "#ea9187"],
  ["#273657", "#8d5262", "#ffc280"],
  ["#12375a", "#136589", "#86ebe7"],
  ["#193d54", "#306c76", "#ffd9a0"],
  ["#231d41", "#74405c", "#ff9864"],
  ["#090f29", "#273364", "#967ac0"],
  ["#050d20", "#142d4a", "#398aa1"],
];
const palettes = {
  aurora: ["#051b2d", "#10484c", "#57e8ca"],
  dunes: ["#361e31", "#833e35", "#f9b65f"],
  ink: ["#070908", "#0a1015", "#101720"],
};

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

export function palette(scene: Scene, time: number) {
  const i = Math.floor(time);
  const from = stops[i];
  const to = stops[(i + 1) % stops.length];
  const colors =
    scene === "sky"
      ? from?.map((color, n) => `color-mix(in srgb, ${color}, ${to?.[n]} ${(time - i) * 100}%)`)
      : palettes[scene];
  return {
    "--zenith": colors?.[0],
    "--sky": colors?.[1],
    "--horizon": colors?.[2],
  } as CSSProperties;
}

// Deterministic spacing avoids a sky that flickers when the verse changes.
const stars = Array.from({ length: 96 }, (_, i) => ({
  x: (i * 67.315) % 100,
  y: (i * i * 0.113 + i * 12.345) % 65,
  radius: i % 9 === 0 ? 1.6 : 0.8,
}));

export function Landscape({ scene, time }: { scene: Scene; time: number }) {
  if (scene === "ink") return null;
  const night =
    scene === "sky"
      ? Math.max(0, Math.min(1, time - 4, 7.8 - time), 0.8 - time)
      : Number(scene === "aurora");
  return (
    <div className="listen-landscape" aria-hidden="true">
      <svg aria-hidden="true" width="100%" height="100%" style={{ opacity: night }}>
        {stars.map(({ x, y, radius }) => (
          <circle key={x} cx={`${x}%`} cy={`${y}%`} r={radius} fill="#fff" opacity={0.6} />
        ))}
      </svg>
      <div className="listen-sun" style={{ opacity: 1 - night }} />
      <svg
        aria-hidden="true"
        viewBox="0 0 1200 320"
        preserveAspectRatio="none"
        className="listen-hills"
      >
        <path
          fill="var(--sky)"
          opacity=".5"
          d="M0 58Q96 53 235 94T535 112Q742 84 813 88Q936 94 1200 45V320H0Z"
        />
        <path
          fill="var(--zenith)"
          opacity=".6"
          d="M0 76Q160 29 345 98T707 142Q935 85 1200 119V320H0Z"
        />
        <path fill="var(--zenith)" d="M0 134Q250 86 481 140T892 137Q1081 81 1200 97V320H0Z" />
        <path
          fill="#050e21"
          opacity=".35"
          d="M0 133Q126 133 341 172T801 161Q1050 135 1200 181V320H0Z"
        />
      </svg>
    </div>
  );
}
