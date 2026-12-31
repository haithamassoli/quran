/**
 * `AbortSignal.any` for the browsers without it: Safari before 17.4, on every iPhone that stays on iOS 16, Chrome before
 * 116 and Firefox before 124. Without it no recitation plays or downloads there, and only the first page has its font.
 *
 * The signals given hold the one returned, until the first of them aborts and lets go of the others. They hold it
 * strongly on purpose: held weakly, as the standard has it, WebKit may collect it while an answer still arrives, which
 * then nothing ends. So a signal that lives long belongs beside a timeout here, which always lets go of it.
 */
export function anySignal(signals: Iterable<AbortSignal>) {
  const sources = [...signals];
  const controller = new AbortController();
  const stop = (first: AbortSignal) => {
    for (const source of sources) source.removeEventListener("abort", heard);
    controller.abort(first.reason);
  };
  const heard = (event: Event) => stop(event.currentTarget as AbortSignal);
  const aborted = sources.find((source) => source.aborted);
  if (aborted) stop(aborted);
  else for (const source of sources) source.addEventListener("abort", heard);
  return controller.signal;
}
