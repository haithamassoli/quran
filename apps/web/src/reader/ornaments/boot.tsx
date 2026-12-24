"use client";

import { useEffect } from "react";
import { defaultOrnaments, ornamentStyles, toOrnaments, wearOrnaments } from ".";

const named = ornamentStyles.filter((style) => style !== defaultOrnaments);
// The names are constants, but JSON leaves `<` as it is and a `</script>` among them would end the script: escaped, as in
// json-ld.tsx, which also answers CodeQL's js/bad-code-sanitization.
const names = JSON.stringify(named).replace(/</g, "\\u003c");
const script = `(function(){try{var o=localStorage.getItem("reader-ornaments");if(${names}.includes(o))document.documentElement.dataset.ornaments=o}catch(e){}})()`;

/**
 * Names the stored «السمة» on <html> while the HTML is still being parsed, as next-themes does for light and dark:
 * after hydration the site would show in the default colours first and then change. Classic and not `async`, unlike the
 * reader's (boot.tsx), so it has run before the first paint; it stands below that one, which must not wait with it.
 * Inert when React renders it on the client, as the guide "Preventing flash before hydration" has it.
 *
 * The effect does what the script cannot: it colours the browser's own bar on every page (React finds its `<meta>` by
 * the colour the server wrote, so that must not change before hydration), and names the theme where React made the
 * document itself (app/global-error.tsx).
 */
export function OrnamentsBoot() {
  useEffect(() => {
    try {
      wearOrnaments(toOrnaments(localStorage.getItem("reader-ornaments")));
    } catch {
      // Storage is blocked: the default, as the server wrote it.
    }
  }, []);
  return (
    <script
      type={typeof window === "undefined" ? "text/javascript" : "text/plain"}
      suppressHydrationWarning
      // biome-ignore lint/security/noDangerouslySetInnerHtml: written here, with only the names of the themes put into it.
      dangerouslySetInnerHTML={{ __html: script }}
    />
  );
}
