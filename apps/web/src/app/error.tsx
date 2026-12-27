"use client";

import { useEffect } from "react";
import { ServerError } from "@/components/server-error";
import { useFirstTranslations } from "@/i18n/use-first";

/**
 * A page that failed to render below the root layout: the header and footer stay, and «أعد المحاولة» fetches and
 * renders the segment again. A server error reaches here as a generic message with a digest, which is shown so a
 * report can be matched with the server's log; its message never is, as it may carry internals.
 */
export default function ErrorPage({ error, retry }: { error: unknown; retry: () => void }) {
  const t = useFirstTranslations("ServerError");
  const digest = error instanceof Error && "digest" in error ? String(error.digest) : undefined;

  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <ServerError retry={retry}>
      {digest ? (
        <p className="text-sm">
          {t.rich("reference", {
            digest,
            code: (chunks) => (
              <code dir="ltr" className="font-mono">
                {chunks}
              </code>
            ),
          })}
        </p>
      ) : undefined}
    </ServerError>
  );
}
