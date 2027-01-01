"use client";

/**
 * Starts the reader's first requests while the HTML is still being parsed, instead of after its code has loaded
 * and hydrated: the catalog, the page the reader will open, that page's rows of the tajweed index and its QCF 4
 * font (which draw its text, qcf.ts), and the ornament of a surah's header on it. Without it they form a chain
 * behind the JavaScript (code, then the catalog, then the page, then its font), and the mushaf appears seconds after
 * the page itself.
 *
 * It is an async module in the <head>: the browser runs one at once, where a classic script waits for the
 * stylesheets above it, which on a slow connection held every one of these requests back for a second. There it runs
 * on every page of the site, and goes no further on one without the reader; and it works the theme out by itself,
 * before next-themes has written it on <html>.
 *
 * The script picks the page as `start()` in reader.tsx does: that of an older `#page-N` or `#ayah-…`, else the one the
 * server named for the address (page-hint.ts), else the page last read on the home page. The offline shell is the home
 * page at every address and names none: there the path tells the page, or the catalog that of a surah, a juz or a hizb.
 * An installed mushaf finds the page of an ayah without the network, so that search is left to the reader.
 *
 * It only fetches: [readData] takes the catalog, page and search responses over, qcf.ts the index
 * rows and the font (data.ts `takeEarly`), which it still verifies against the index before it uses it. The font is
 * fetched as qcf.ts fetches it (`cors`), so either can use the other's cache entry. It is left out when it is kept
 * already (qcf.ts), and when the mushaf is installed (offline.tsx), whose pages draw their own line images
 * (prepare.ts). The ornament lands in the browser's cache, where the stylesheet finds it; as large as the font,
 * which draws the text, it waits for the font. It is the one of the reader's «السمة»
 * (ornaments/ `surahFrame`).
 *
 * The lines the font does not have, a surah's header and the basmala that stands apart from its text (a `0` in the
 * page's row of the index), are asked for as soon as that is known, and ahead of the scripts: the page is not drawn
 * without them (prepare.ts), and asked for by the reader's code they kept every surah's first page waiting behind that
 * of the controls. The rest of the page's line images, larger together than its font, are asked for only when the font
 * host has not answered [LINES_AFTER_MS] after the page's data came, or failed: then the opening page draws from
 * whichever arrives first (pages.tsx `prepare`). `lines/N` tells the reader which it was.
 *
 * On 3G the host is often only a moment late, queued behind the scripts. When it answers before any of those images has
 * come, and before the reader's code waits for them, they are given up again, as if it had answered in time. If the font
 * then fails all the same, the reader asks for them itself. Safari lets them finish, and the reader finds them there.
 * The ornament is left to the stylesheet then: the images had kept it behind the reader's code, and beside that code it
 * held the page back for half a second.
 *
 * A visit in the text or the tafsir mode or on the listening screen (reader.tsx `opensIn`) is shown text instead: the
 * page's data, the font of its words, which the stylesheet asks for only once there are words to draw, and the chosen
 * tafsirs of the pack (study/choices.ts, study/books.ts). The page's own drawing is left out there, 113 KB of font that
 * nothing would show, except in a window wide enough to have the page beside the text, which the listening screen never
 * has. The way back from there needs the page: the reader's code asks for its font before it draws the screen
 * (pages.tsx `prepareReturn`), and what has to come before that, small as it is, is asked for here: the rows of the index,
 * the lines the font does not have, and the connection to the font host. An older `#page-N` is a link, which opens no
 * session the last visit left.
 *
 * A visit in memorization is drawn from the line images alone (lines.ts): they are asked for once the page's data is
 * here, and neither the font nor the index that checks it. Safari holds an image of ordinary priority back while scripts
 * are on their way, so there they are urgent. In Chromium (`userAgentData` is its alone) they are not: it sends them at
 * once either way, and urgent ones made the page later on slow 4G.
 *
 * A page the reader asked for first (the catalog having arrived before this script's own copy of it) is left alone.
 * A guess that turns out wrong costs one page of downloads, never a wrong page. A soft navigation does not run the
 * script, and the reader then asks for everything itself as before.
 */
import { LINES_AFTER_MS } from "./late";
import { defaultOrnaments, paintedStyles } from "./ornaments";
import { pageHint } from "./page-hint";
import { PART_PAGES } from "./tajweed/parts";
import { spreadQuery } from "./window-shape";

/** A function, so that the browser's copy of this file, which never runs it, is built without its text. */
const script = () => `(function(){try{
var m=/^\\/(?:(surah|page|juz|hizb)\\/([1-9]\\d{0,2})(?:\\/([1-9]\\d{0,2})(?:-\\d{1,3})?)?)?$/.exec(location.pathname);if(!m||m[3]&&m[1]!=="surah")return;
var b=window.__readerBoot={},k=window.caches,s=location.search,v=m[1]&&(/[?&]mode=(\\w+)/.exec(s)||[])[1]||!m[1]&&!location.hash&&saved("reader-session")||saved("reader-mode"),o=v==="listening",z=v==="practice",t=o||v==="text"||v==="tafsir";
function saved(n){try{return localStorage.getItem(n)}catch(e){return null}}
function keep(p,r){b[p]=r;r.catch(function(){});return r}
function json(q){q=q.then(function(r){return r.ok&&r.clone().json()});q.catch(function(){});return q}
function get(p){return keep(p,fetch("/api/mushaf/"+p))}
function img(u,p){var i=new Image();i.crossOrigin="anonymous";if(p)i.fetchPriority=p;i.src="/api/mushaf/"+u;return i}
function night(){var t=saved("theme");return t==="dark"||(!t||t==="system")&&matchMedia("(prefers-color-scheme: dark)").matches}
function link(a){document.head.append(Object.assign(document.createElement("link"),{crossOrigin:"anonymous"},a))}
function text(n){link({rel:"preload",as:"font",type:"font/ttf",href:"/api/mushaf/fonts/Hafs_18.ttf"});if(o)link({rel:"preconnect",href:"https://verses.quran.foundation"});
if(v==="tafsir"&&!/[?&]tafsir=/.test(s))(JSON.parse(saved("aywabayan.tafsir"))||{books:[1]}).books.forEach(function(i){if(i>0&&i<=6)get("tafsir/"+i+"/"+n)})}
function page(n){if(!(n>=1&&n<=604)||"page/"+n in b)return;
var f="https://verses.quran.foundation/fonts/quran/hafs/v4/colrv1/ttf/p"+n+".ttf",e={},quit,p=json(get("page/"+n)),i="tajweed/"+Math.ceil(n/${PART_PAGES});
if(t)try{text(n)}catch(e){}
if(t&&!o&&!matchMedia("${spreadQuery}").matches)return;
if(z){function draw(){p.then(function(d){if(d)d.lines.forEach(function(l){if(!l.empty)img("lines/"+n+"/"+l.line+".png","userAgentData"in navigator?"":"high")})}).then(frame,frame)}
return k?k.match("/api/mushaf/page/"+n,{cacheName:"aywabayan-reader-v1"}).then(function(r){r?frame():draw()},draw):draw()}
Promise.all([p,keep(i,fetch("/api/"+i)).then(function(r){return r.clone().text()})]).then(function(a){
var g=a[1].split("\\n").filter(function(w){return w.indexOf(n+" ")===0})[0].split(" ")[3].split(",");
a[0].lines.forEach(function(l){if(!l.empty&&!l.image&&g[l.line-1]==="0")e[l.line]=img("lines/"+n+"/"+l.line+".png","high")})}).catch(function(){});
if(o)return;
function frame(){if(quit)return;p.then(function(d){if(!d||!d.headers.length)return;var o=saved("reader-ornaments");img((o==="classic"?"ornaments/chapter_header":"frames/"+(${JSON.stringify(paintedStyles)}.includes(o)?o:"${defaultOrnaments}")+"/surah")+(night()?"_night":"")+".webp")}).catch(function(){})}
function font(){var a=keep("font/"+n,fetch(f,{mode:"cors",signal:AbortSignal.timeout?AbortSignal.timeout(20000):undefined}));
a.then(function(r){return r.clone().arrayBuffer()}).then(frame,frame);
keep("lines/"+n,new Promise(function(y,x){function late(){setTimeout(x,${LINES_AFTER_MS})}p.then(late,late);a.then(function(r){r.ok?y(r):x()},x)})).catch(function(){
return p.then(function(d){var w=[];if(d)d.lines.forEach(function(l){if(!l.empty&&!l.image&&!e[l.line])w.push(img("lines/"+n+"/"+l.line+".png"))});
return a.then(function(r){if(!r.ok||!b["lines/"+n]||w.some(function(i){return i.complete}))return;quit=1;b["lines/"+n]=a;w.forEach(function(i){i.removeAttribute("src")})})})}).catch(function(){})}
if(!k)return font();
Promise.all([k.match("/api/mushaf/page/"+n,{cacheName:"aywabayan-reader-v1"}),k.match(f,{cacheName:"aywabayan-tajweed-v1"})]).then(function(r){if(r[0]||r[1])frame();else font()},font).catch(function(){})}
var c=get("catalog"),h=location.hash,l=/^#page-(\\d{1,3})$/.exec(h),a=/^#ayah-(\\d{4,6})$/.exec(h),q=l?0:a?Math.floor(a[1]/1000)+":"+a[1]%1000:m[3]&&m[2]+":"+m[3],w=!a&&document.querySelector('meta[name="${pageHint}"][content^="'+location.pathname+'="]');
function find(){json(get("search?q="+q)).then(function(d){if(d&&d.ayahs[0])page(d.ayahs[0].page)}).catch(function(){})}
function start(f){json(c).then(function(d){var e=d&&f(d);if(e)page(e.page)}).catch(function(){})}
if(l)page(+l[1]);
else if(w)page(+w.content.split("=")[1]);
else if(q){if(k)k.match("/api/mushaf/lookup",{cacheName:"aywabayan-reader-v1"}).then(function(r){if(!r)find()},find);else find()}
else if(m[1]==="page")page(+m[2]);
else if(m[1])start(function(d){return m[1]==="surah"?d.surahs[m[2]-1]:m[1]==="juz"?d.juz[m[2]-1]:d.quarters[(m[2]-1)*4]});
else{var n=Number(saved("reader-page"));page(Number.isInteger(n)&&n>=1&&n<=604?n:1)}
}catch(e){}})()`;

/**
 * The script as the guide "Preventing flash before hydration" writes an inline script: run by the browser from the
 * server's HTML, inert when React renders it on the client, which would otherwise warn about a script element.
 */
export function ReaderBoot() {
  return (
    <script
      type={typeof window === "undefined" ? "module" : "text/plain"}
      async
      suppressHydrationWarning
      // biome-ignore lint/security/noDangerouslySetInnerHtml: written here, with only this site's constants in it.
      dangerouslySetInnerHTML={{ __html: typeof window === "undefined" ? script() : "" }}
    />
  );
}
