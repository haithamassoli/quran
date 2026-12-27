"use client";

import { useEffect } from "react";
import {
  type Background,
  backgrounds,
  defaultOrnaments,
  ornamentStyles,
  toOrnaments,
  wearTheme,
} from ".";

const named = ornamentStyles.filter((style) => style !== defaultOrnaments);
// The names are constants, but JSON leaves `<` as it is and a `</script>` among them would end the script: escaped, as in
// json-ld.tsx, which also answers CodeQL's js/bad-code-sanitization.
const list = (names: readonly string[]) => JSON.stringify(names).replace(/</g, "\\u003c");
/** A function, so that the browser's copy of this file, which never runs it, is built without its text. */
const script = () =>
  `(function(){try{var d=document.documentElement.dataset,o=localStorage.getItem("reader-ornaments"),b=${list(backgrounds)}.filter(function(n){return localStorage.getItem("reader-"+n)==="1"}).join(" ");if(${list(named)}.includes(o))d.ornaments=o;if(b)d.background=b}catch(e){}})()`;

/**
 * Names the stored «السمة» and background on <html> while the HTML is still being parsed, as next-themes does for
 * light and dark: after hydration the site would show in the default colours first and then change. Inert when React
 * renders it on the client, as the guide "Preventing flash before hydration" has it.
 *
 * Classic and not `async`, unlike the reader's (boot.tsx): it waits for the stylesheets above it, and the parser waits
 * with it. So the parser comes to <body> with the stylesheets in, and next-themes' script, the first thing there, names
 * the dark theme before a frame is drawn. An async module let the parser go on: that script and the first frame then
 * waited for the same stylesheets, mostly the frame came first, and a reader in the dark saw a flash of the light page.
 *
 * Chrome asks for the page's own scripts only when the parser has come to <body>, so they wait too, and that is as well.
 * Asked for beside the stylesheets they are answered beside them, the host knowing no order of urgency: in most visits
 * one of the seven stylesheets came behind them, and on slow 4G the first paint was a second later, for a page less than
 * a tenth of a second sooner.
 *
 * The effect does what the script cannot: it colours the browser's own bar on every page (React finds its `<meta>` by
 * the colour the server wrote, so that must not change before hydration), and names the theme where React made the
 * document itself (app/global-error.tsx).
 */
export function OrnamentsBoot() {
  useEffect(() => {
    try {
      const on = (name: Background) => localStorage.getItem(`reader-${name}`) === "1";
      wearTheme(toOrnaments(localStorage.getItem("reader-ornaments")), {
        white: on("white"),
        cream: on("cream"),
        black: on("black"),
      });
    } catch {
      // Storage is blocked: the default, as the server wrote it.
    }
  }, []);
  return (
    <script
      type={typeof window === "undefined" ? "text/javascript" : "text/plain"}
      suppressHydrationWarning
      // biome-ignore lint/security/noDangerouslySetInnerHtml: written here, with only the names of the themes put into it.
      dangerouslySetInnerHTML={{ __html: typeof window === "undefined" ? script() : "" }}
    />
  );
}
