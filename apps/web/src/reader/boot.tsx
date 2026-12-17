"use client";

/**
 * Starts the reader's first requests while the HTML is still being parsed, instead of after its code has loaded
 * and hydrated: the catalog, the page the reader will open, that page's line images and the ornament of a surah's
 * header on it. Without it they form a chain behind the JavaScript (code, then the catalog, then the page, then its
 * images), and the mushaf appears seconds after the page itself. The ayah numbers' font is left to the stylesheet:
 * preloaded, its 75 KB went at the highest priority and delayed the stylesheets themselves on a slow connection.
 *
 * The script picks the page as `start()` in reader.tsx does: `#page-N`, else the surah's first page (once the
 * catalog is there), else the page last read on the home page; `#ayah-…` needs a search and is left to the reader.
 * It only fetches: [readData] takes the catalog and page responses over (data.ts `takeEarly`), and the images land
 * in the browser's cache, where `prepare()` (pages.tsx) and the stylesheet find them. A page the reader asked for
 * first (the catalog having arrived before this script's own copy of it) is left alone; a page of an installed
 * mushaf carries its lines inside it, which have nothing to fetch. A guess that
 * turns out wrong costs one page of downloads, never a wrong page. A soft navigation does not run the script, and
 * the reader then asks for everything itself as before.
 */
const script = `(function(){try{
var b=window.__readerBoot={},d=document,t=d.documentElement.getAttribute("data-theme")==="dark"?"_night":"";
function get(p){var r=b[p]=fetch("/api/mushaf/"+p);r.catch(function(){});return r}
function img(u){var i=new Image();i.crossOrigin="anonymous";i.src=u}
function page(n){if(!(n>=1&&n<=604)||"page/"+n in b)return;get("page/"+n).then(function(r){return r.ok&&r.clone().json()}).then(function(p){if(!p)return;
p.lines.forEach(function(l){if(!l.empty&&!l.image)img("/api/mushaf/lines/"+n+"/"+l.line+".png")});
if(p.headers.length)img("/api/mushaf/ornaments/chapter_header"+t+".webp")}).catch(function(){})}
var c=get("catalog"),h=location.hash,m=/^#page-(\\d{1,3})$/.exec(h),s=/^\\/surah\\/(\\d{1,3})$/.exec(location.pathname);
if(m)page(+m[1]);else if(h)return;else if(s)c.then(function(r){return r.ok&&r.clone().json()}).then(function(k){var e=k&&k.surahs[s[1]-1];if(e)page(e.page)}).catch(function(){});
else{var n=Number(localStorage.getItem("reader-page"));page(Number.isInteger(n)&&n>=1&&n<=604?n:1)}
}catch(e){}})()`;

/**
 * The script as the guide "Preventing flash before hydration" writes an inline script: run by the browser from the
 * server's HTML, inert when React renders it on the client, which would otherwise warn about a script element.
 */
export function ReaderBoot() {
  return (
    <script
      type={typeof window === "undefined" ? "text/javascript" : "text/plain"}
      suppressHydrationWarning
      // biome-ignore lint/security/noDangerouslySetInnerHtml: a constant written here, with no outside input.
      dangerouslySetInnerHTML={{ __html: script }}
    />
  );
}
