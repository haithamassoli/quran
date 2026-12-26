import { type ReactNode, useState } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import { formatNumber } from "@/lib/format";
import { pageSlider } from "./chrome-parts";
import { useSplit } from "./split";
import type { Catalog, GoTo } from "./types";

export interface SliderProps {
  page: number;
  catalog: Catalog;
  goTo: GoTo;
}

/** The surahs on page [n], the first one first: a page can hold the end of one and the start of the next. */
export function surahsOn(catalog: Catalog, n: number) {
  return catalog.surahs.filter((s) => s.page <= n && (s.end ?? 604) >= n);
}

/** The surahs on page [page] over the page and its juz, as the slider's card and the toolbar's navigator show them. */
export function PagePlace({ catalog, page }: { catalog: Catalog; page: number }) {
  const t = useFirstTranslations("Reader");
  return (
    <>
      <p className="page-place-surahs">
        {surahsOn(catalog, page)
          .map((s) => s.name)
          .join(" · ")}
      </p>
      <p className="page-place-page">
        {t("page", { page: formatNumber(page) })} ·{" "}
        {t("juz", {
          juz: formatNumber(catalog.juz.findLast((j) => j.page <= page)?.juz ?? 1),
        })}
      </p>
    </>
  );
}

export interface SliderInputProps extends SliderProps {
  /** On end, page 1 at the top. */
  vertical?: boolean;
  /** The page the thumb is on while it is moved. */
  preview: number | undefined;
  onPreview: (page: number | undefined) => void;
}

/** The slider itself (page-slider-input.tsx), or the room it takes until its code is here (chrome-parts.ts). */
function SliderInput(props: SliderInputProps) {
  const Input = useSplit(pageSlider);
  if (Input) return <Input {...props} />;
  return (
    <div className="page-slider" data-orientation={props.vertical ? "vertical" : "horizontal"} />
  );
}

/**
 * The page slider, page 1 at its right end (at the top when [vertical]), with a card naming the surahs, page and
 * juz while it is dragged (the rail shows it beside itself; the toolbar's navigator names them in place).
 * [children] are laid out around it by the bar or the rail that holds it.
 */
export function PageSlider({
  page,
  vertical,
  children,
  ...place
}: SliderProps & {
  vertical?: boolean;
  children: (slider: ReactNode, card: ReactNode, shown: number) => ReactNode;
}) {
  const [preview, setPreview] = useState<number>();
  const shown = preview ?? page;
  const card = preview && (
    <div className="page-card settles" aria-hidden="true">
      <PagePlace catalog={place.catalog} page={shown} />
    </div>
  );
  const slider = (
    <SliderInput
      {...place}
      page={page}
      vertical={vertical}
      preview={preview}
      onPreview={setPreview}
    />
  );
  return children(slider, card, shown);
}
