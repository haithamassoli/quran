import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import type { Ayah, Catalog, ReaderPage } from "../types";

export interface TextMushafProps {
  page: ReaderPage;
  catalog: Catalog;
  /** The ayah a link or a search result opened, highlighted like on the mushaf page. */
  selected?: number;
  /** The ayah being recited, `surah * 1000 + ayah`. */
  playing?: number;
  /** The text size, a factor of the default (the `textScale` preference, 0.8 to 2.5). */
  scale: number;
  /** A pinch or a shortcut asks for another size; the reader clamps and stores it. */
  onScale: (next: number) => void;
  onAyah: (ayah: Ayah, page: ReaderPage) => void;
}

/**
 * «المصحف النصي»: the ayahs of one mushaf page as text in the Hafs font, which the reader can size. The reader
 * scrolls it in `.reader-text`, which keeps it clear of the bars and the rails.
 */
export function TextMushaf({ page, catalog, selected, playing, scale, onAyah }: TextMushafProps) {
  const t = useTranslations("Reader");
  return (
    <article
      className="mx-auto max-w-3xl px-4 quran-font leading-[2.2] text-justify"
      style={{ fontSize: `${1.75 * scale}rem` }}
      aria-label={t("page", { page: formatNumber(page.page) })}
      data-page={page.page}
    >
      {page.ayahs.map((ayah) => (
        <button
          key={ayah.key}
          type="button"
          data-ayah={ayah.key}
          aria-label={t("ayah", {
            surah: catalog.surahs[ayah.surah - 1]?.name ?? "",
            ayah: formatNumber(ayah.ayah),
          })}
          aria-current={selected === ayah.key ? "location" : undefined}
          data-playing={playing === ayah.key ? "" : undefined}
          className="inline rounded-lg text-start hover:bg-muted aria-[current=location]:bg-[var(--selection)] data-playing:bg-[var(--playing)]"
          onClick={() => onAyah(ayah, page)}
        >
          {ayah.text} {/* The Hafs font draws an ayah's number as its end medallion. */}
          <span className="text-[var(--quran-tint)]">{formatNumber(ayah.ayah)}</span>{" "}
        </button>
      ))}
    </article>
  );
}
