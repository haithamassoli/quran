import { BookOpenText, Play, Repeat } from "lucide-react";
import { useTranslations } from "next-intl";
import { reference } from "../navigation/common";
import { Sheet } from "../sheet";
import type { Catalog } from "../types";

/** What a long press on an ayah of the list offers (native `AyahActions.kt`). An excerpt has nothing to repeat. */
export function AyahActions({
  catalog,
  ayah,
  onListen,
  onRepeat,
  onTafsir,
  onClose,
}: {
  catalog: Catalog;
  /** Its key. */
  ayah: number;
  onListen: () => void;
  onRepeat: (() => void) | undefined;
  onTafsir: () => void;
  onClose: () => void;
}) {
  const t = useTranslations("ListeningUi");
  const n = useTranslations("Navigation");
  const choices = [
    { icon: Play, label: t("fromHere"), act: onListen },
    onRepeat && { icon: Repeat, label: t("repeatAyah"), act: onRepeat },
    { icon: BookOpenText, label: n("library"), act: onTafsir },
  ];
  return (
    <Sheet title={reference(catalog, ayah)} onClose={onClose}>
      <div className="listen-options p-4">
        {choices.map(
          (choice) =>
            choice && (
              <button
                key={choice.label}
                type="button"
                className="listen-option display-row"
                onClick={() => {
                  onClose();
                  choice.act();
                }}
              >
                <choice.icon className="size-6 shrink-0 text-primary" aria-hidden="true" />
                <span className="flex-1 text-start">{choice.label}</span>
              </button>
            ),
        )}
      </div>
    </Sheet>
  );
}
