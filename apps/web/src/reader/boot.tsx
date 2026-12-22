"use client";

import { PART_PAGES } from "./tajweed/parts";

/**
 * Starts the reader's first requests while the HTML is still being parsed, instead of after its code has loaded
 * and hydrated: the catalog, the page the reader will open, its part of the tajweed index and its QCF 4 font (which
 * draw its text, qcf.ts), and the ornament of a surah's header on it. Without it they form a chain behind the
 * JavaScript (code, then the catalog, then the page, then its font), and the mushaf appears seconds after the page
 * itself. The ayah numbers' font is left to the stylesheet: preloaded, its 75 KB went at the highest priority and
 * delayed the stylesheets themselves on a slow connection.
 *
 * The script picks the page as `start()` in reader.tsx does: `#page-N`, else the surah's first page (once the
 * catalog is there), else the page last read on the home page; `#ayah-…` needs a search and is left to the reader.
 * It only fetches: [readData] takes the catalog and page responses over, qcf.ts the index and the font (data.ts
 * `takeEarly`), which it still verifies against the index before it uses it; the ornament lands in the browser's
 * cache, where the stylesheet finds it. The font is fetched as qcf.ts fetches it (`cors`), so either can use the
 * other's cache entry. It is left out when the mushaf is installed (offline.tsx): its pages draw their own line
 * images then, and take the font only when it is kept already (prepare.ts). The page's line images come too when the
 * font is not kept in Cache Storage yet (qcf.ts): on a first visit the opening page draws from whichever of the two
 * arrives first (pages.tsx `prepare`), and the font host is slower to answer a first request than the site. A page
 * the reader asked for first (the catalog having arrived before this script's own copy of it) is left alone. A guess
 * that turns out wrong costs one page of downloads, never a wrong page. A soft navigation does not run the script,
 * and the reader then asks for everything itself as before.
 */
const script = `(function(){try{
var b=window.__readerBoot={},d=document,t=d.documentElement.getAttribute("data-theme")==="dark"?"_night":"";
function keep(p,r){b[p]=r;r.catch(function(){});return r}
function get(p){return keep(p,fetch("/api/mushaf/"+p))}
function img(u){var i=new Image();i.crossOrigin="anonymous";i.src=u}
function page(n){if(!(n>=1&&n<=604)||"page/"+n in b)return;
var i="tajweed/"+Math.ceil(n/${PART_PAGES});keep(i,fetch("/api/"+i));var f="https://verses.quran.foundation/fonts/quran/hafs/v4/colrv1/ttf/p"+n+".ttf",k=window.caches;
function font(){keep("font/"+n,fetch(f,{mode:"cors"}))}
if(k)k.match("/api/mushaf/page/"+n,{cacheName:"aywabayan-reader-v1"}).then(function(r){if(!r)font()},font);else font();
get("page/"+n).then(function(r){return r.ok&&r.clone().json()}).then(function(p){if(!p)return;
if(p.headers.length)img("/api/mushaf/ornaments/chapter_header"+t+".webp");
function lines(){p.lines.forEach(function(l){if(!l.empty&&!l.image)img("/api/mushaf/lines/"+n+"/"+l.line+".png")})}
if(!k)return lines();k.open("aywabayan-tajweed-v1").then(function(c){return c.match(f)}).then(function(r){if(!r)lines()},lines)}).catch(function(){})}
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
