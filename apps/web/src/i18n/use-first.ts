import { type createTranslator, useTranslations } from "next-intl";
import type { FirstMessages } from "./first";

/**
 * `useTranslations` for what can be on the first screen, where only the messages of first.ts are there. Any other
 * would show the reader its key, and next-intl's own type, which knows the whole catalogue, would let it: this one
 * does not compile. A component that uses it works inside a feature too, which has every message.
 */
export const useFirstTranslations = useTranslations as <N extends keyof FirstMessages>(
  namespace: N,
) => ReturnType<typeof createTranslator<FirstMessages, N>>;
