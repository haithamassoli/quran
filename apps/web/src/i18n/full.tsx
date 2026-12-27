import { NextIntlClientProvider } from "next-intl";
import type { ComponentType } from "react";

/** The whole catalogue, one file for every feature: a page brings only what its first screen can show (first.ts). */
export const loadMessages = () => import("../../messages/ar.json").then((m) => m.default);

/**
 * A feature with the messages it draws with. The provider stands around the feature, not around the reader: messages
 * that arrive there would draw every mushaf page again. The code and the messages are asked for together, and either
 * one failing fails the feature.
 *
 * Every call gives the same component, so that one that is open is not mounted again.
 */
export function localized<Props extends object>(load: () => Promise<ComponentType<Props>>) {
  let made: ComponentType<Props> | undefined;
  return async () => {
    const [Feature, messages] = await Promise.all([load(), loadMessages()]);
    made ??= function Localized(props: Props) {
      return (
        <NextIntlClientProvider locale="ar" messages={messages}>
          <Feature {...props} />
        </NextIntlClientProvider>
      );
    };
    return made;
  };
}
