import { useTranslations } from "next-intl";
import { formatNumber } from "@/lib/format";
import { recitationSize } from "./reciters";

/** A size in words: «نحو ١٫٢ غيغابايت», or without «نحو» when `short`. */
export function useSize() {
  const t = useTranslations("Audio");
  return (bytes: number, short = false) => {
    const { amount, gigabytes } = recitationSize(bytes);
    const key = short ? (gigabytes ? "gb" : "mb") : gigabytes ? "sizeGb" : "sizeMb";
    return t(key, { amount: formatNumber(amount) });
  };
}
