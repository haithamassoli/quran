import {
  AudioLines,
  BookOpenText,
  Globe,
  Headphones,
  MessagesSquare,
  Play,
  Quote,
  Radio,
  Tv,
} from "lucide-react";
import type { ReactNode } from "react";
import type { RadioSection } from "@/lib/quran/radio";
import { cookie } from "../cookie";
import { type SurahPalette, surahPalette } from "../listening/palettes";

/** «الأدعية»: two raised hands, the phones' `ic_dua.xml`. */
const hands =
  "M10.5 21H7.2C5.5 21 4.3 19.9 3.8 18.4L2.1 12.6C1.8 11.6 3.2 11 3.7 12L5.6 15.4V5.2C5.6 3.9 7.5 3.9 7.6 5.2L8.1 11.4 8.6 4.2C8.7 3 10.5 3 10.5 4.2zM13.5 21H16.8C18.5 21 19.7 19.9 20.2 18.4L21.9 12.6C22.2 11.6 20.8 11 20.3 12L18.4 15.4V5.2C18.4 3.9 16.5 3.9 16.4 5.2L15.9 11.4 15.4 4.2C15.3 3 13.5 3 13.5 4.2z";

/**
 * The sign of each section, the shape it stands in (Material's own, as paths in a box 100 wide) and the surah whose
 * colours it has: the same as on the phones (native `radio/RadioScreen.kt`, `RadioArtwork.kt`).
 */
const looks: Record<RadioSection, { icon: ReactNode; shape: string; colours: number }> = {
  mix: { icon: <Radio />, shape: cookie(46, 4), colours: 1 },
  reciters: { icon: <AudioLines />, shape: cookie(44, -6, 4), colours: 2 },
  tafsir: {
    icon: <BookOpenText />,
    shape: "M3 50A47 47 0 0 1 97 50V82A15 15 0 0 1 82 97H18A15 15 0 0 1 3 82Z",
    colours: 3,
  },
  sunnah: { icon: <Quote fill="currentColor" />, shape: cookie(42, 8, 8), colours: 12 },
  adhkar: {
    icon: (
      <svg viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
        <path d={hands} />
      </svg>
    ),
    shape: cookie(45, 5, 8),
    colours: 4,
  },
  fatwas: { icon: <MessagesSquare />, shape: cookie(46, 3, 5), colours: 9 },
  tabari: { icon: <Headphones />, shape: cookie(45, 4, 6), colours: 8 },
  channels: {
    icon: <Tv />,
    shape:
      "M30 4H70A26 26 0 0 1 96 30V70A26 26 0 0 1 70 96H30A26 26 0 0 1 4 70V30A26 26 0 0 1 30 4Z",
    colours: 7,
  },
  videos: { icon: <Play fill="currentColor" />, shape: cookie(41, -9, 4), colours: 10 },
  translations: { icon: <Globe />, shape: "M50 3A47 47 0 0 1 50 97A47 47 0 0 1 50 3Z", colours: 6 },
};

export const paletteOf = (section: RadioSection): SurahPalette =>
  surahPalette(looks[section].colours);

/** The colours of no section: ink, on which those of them all stand side by side (native `RadioInk`). */
export const ink: SurahPalette = { base: "#101929", mid: "#3a4660", accent: "#ffda93" };

export function SectionBadge({ section }: { section: RadioSection }) {
  const { icon, shape } = looks[section];
  return (
    <span className="radio-badge" aria-hidden="true">
      <svg viewBox="0 0 100 100" aria-hidden="true">
        <path d={shape} fill="currentColor" />
      </svg>
      <span>{icon}</span>
    </span>
  );
}
