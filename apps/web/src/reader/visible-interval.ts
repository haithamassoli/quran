/**
 * Runs [look] now, every [ms] while the page is seen, and at once when it is seen again: for what is only shown, as a
 * voice may go on behind another tab for hours. Ends with the function it returns.
 */
export function everyWhileSeen(ms: number, look: () => void): () => void {
  let timer: number | undefined;
  const follow = () => {
    window.clearInterval(timer);
    if (document.hidden) return;
    look();
    timer = window.setInterval(look, ms);
  };
  follow();
  document.addEventListener("visibilitychange", follow);
  return () => {
    window.clearInterval(timer);
    document.removeEventListener("visibilitychange", follow);
  };
}
