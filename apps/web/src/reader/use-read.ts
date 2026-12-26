import { useEffect, useEffectEvent, useState } from "react";

/**
 * What [read] brings, asked for while it is [wanted] and kept once it is here. After a failure nothing is asked for
 * until `retry`, which drops what is here too: a list may have come without the row that was looked for in it.
 */
export function useRead<T>(read: (signal: AbortSignal) => Promise<T>, wanted = true) {
  const [data, setData] = useState<T>();
  const [failed, setFailed] = useState(false);
  const start = useEffectEvent(read);
  const asking = wanted && !failed && data === undefined;
  useEffect(() => {
    if (!asking) return;
    const controller = new AbortController();
    start(controller.signal).then(
      (data) => {
        if (!controller.signal.aborted) setData(() => data);
      },
      () => {
        if (!controller.signal.aborted) setFailed(true);
      },
    );
    return () => controller.abort();
  }, [asking]);
  return {
    data,
    failed,
    retry: () => {
      setFailed(false);
      setData(undefined);
    },
  };
}
