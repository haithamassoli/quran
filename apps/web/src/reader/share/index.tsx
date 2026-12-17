import { Share2 } from "lucide-react";
import { useTranslations } from "next-intl";
import { useState } from "react";
import { reference } from "../navigation/common";
import { Sheet } from "../sheet";
import type { Tafsir } from "../study/choices";
import type { Ayah, Catalog } from "../types";

export interface SharePageProps {
  catalog: Catalog;
  /** The ayah the sheet opened on: the start of the range. */
  ayah: Ayah;
  /** The reader's chosen tafsirs, for sharing an ayah with its tafsir. */
  tafsir: Tafsir;
  onClose: () => void;
}

/**
 * «مشاركة»: an ayah as text with its link, through the system's share sheet, or copied where the browser has none.
 * When neither works the text is shown to copy by hand.
 */
export function SharePage({ catalog, ayah, onClose }: SharePageProps) {
  const t = useTranslations("Navigation");
  const s = useTranslations("Share");
  const [shared, setShared] = useState<"copied" | "shareError">();
  const title = reference(catalog, ayah.key);
  const text = t("shareText", { text: ayah.text, reference: title });
  const url = new URL(`/#ayah-${ayah.key}`, location.origin).href;

  async function share() {
    try {
      if (navigator.share) {
        await navigator.share({ text, url });
      } else {
        await navigator.clipboard.writeText(`${text}\n${url}`);
        setShared("copied");
      }
    } catch (error) {
      if (!(error instanceof DOMException && error.name === "AbortError")) setShared("shareError");
    }
  }

  return (
    <Sheet title={s("title", { reference: title })} onClose={onClose}>
      <div className="grid gap-3 p-4">
        <p className="quran-font rounded-2xl bg-card p-4 text-2xl leading-[2]">{ayah.text}</p>
        {shared && (
          <div role="status" className="rounded-xl bg-card p-3 text-sm">
            {t(shared)}
            {shared === "shareError" && (
              <p className="mt-2 wrap-anywhere select-all">
                {text}
                <br />
                {url}
              </p>
            )}
          </div>
        )}
        <button type="button" className="primary-btn justify-self-end" onClick={share}>
          <Share2 aria-hidden="true" />
          {s("text")}
        </button>
      </div>
    </Sheet>
  );
}
