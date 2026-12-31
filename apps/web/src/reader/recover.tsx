"use client";

/**
 * Opens the reader after a visit that lost its connection while the page was on its way.
 *
 * A browser asks once for the scripts and stylesheets of a page. When the connection drops for a moment while they
 * load, the page stays on «جارٍ فتح المصحف…» for good once it is back, and the reader's own «إعادة المحاولة» is in the
 * scripts that did not come. So this one stands in the HTML. It hears of each file of the HTML that failed and asks for
 * it until the site answers, and not a server that is busy or broken for the moment. The browser's cache is passed
 * over: it may have the file while the connection is still gone, and a page loaded again then would end on the
 * browser's own error page. "no-cache" is not enough for that: Firefox answers it with the part of the file that had
 * come. Once there is an answer it does one of two things:
 *
 * - for a script, loads the page again. What had come is in the browser's cache. To put the failed scripts in once more
 *   relies on how the bundler waits for its first files, and opened the page no sooner.
 * - for a stylesheet, puts a copy of its element in its place, once, which changes nothing else: the reader may have
 *   opened without it. Only Chrome asks again for an address that is set to itself.
 *
 * It never reloads a page that opens or is in use:
 *
 * - The reader needs every script of the HTML. What its code asks for later it can open without, also before its first
 *   effect; the bundler puts those in without the `async` that React writes on the others.
 * - From that effect on ([readerRuns]) a failure has a message and a button of its own.
 * - A page without the reader (the offline one, «الخصوصية», a 404) is there to be read without its scripts. The error
 *   page that takes the place of a reader which never ran, when a part of the code did not come, is loaded again as
 *   well (`here`).
 *
 * Only a file that failed sets it off, never time, so that no connection is too slow for it. It stops after [RELOADS]
 * reloads in a row that did not bring the reader, as when a file is missing for good. Where the storage that counts
 * them is blocked there is none. The pauses between two questions grow by a second each, and the last is the [TRIES]th:
 * after about seven minutes the page stays as it is, so a file that something blocks is not asked for all day. When the
 * browser says that the connection is back, it asks at once and counts from the start: the pause may be a long one by
 * then. Not every loss is announced that way, so the pauses go on without it.
 *
 * An async module in the <head>, as the one in boot.tsx. Chrome runs it at once; Safari and Firefox only when the
 * stylesheets above it have come or failed, and what failed until then it has not heard. A connection that dropped
 * meanwhile left a stylesheet without rules, though. When it finds one, a script may be lost as well or not, and it
 * cannot tell (resource timing does not either: Safari has a size of 0 for a good file from its cache). So it gives the
 * reader [START_MS] from the moment all files are settled, and loads the page again only if its code does not run then.
 */

declare global {
  interface Window {
    /** The reader's code runs in this page. */
    __readerRuns?: true;
  }
}

const key = "reader-reloads";
const RELOADS = 3;
const TRIES = 30;
/** The reader's code starts about a second after its files are here on a processor 20 times slower than a new Mac's. */
const START_MS = 3000;

/** For the reader's first effect: it is here, so nothing reloads the page, and the next failure starts a new count. */
export function readerRuns() {
  window.__readerRuns = true;
  try {
    sessionStorage.removeItem(key);
  } catch {
    // Storage is blocked: nothing was counted.
  }
}

/** A function, so that the browser's copy of this file, which never runs it, is built without its text. */
const script = () => `(function(){
var w,r;
function ask(u,f,n){
if(n>${TRIES}||f===again&&(window.__readerRuns||document.readyState!=="loading"&&!here()))return;
fetch(u,{cache:"reload"}).then(function(a){if(a.status===429||a.status>=500)throw 0;f(a)}).catch(function(){
var t=setTimeout(go,1e3*n,n+1);
function go(m){clearTimeout(t);removeEventListener("online",on);ask(u,f,m)}
function on(){go(1)}
addEventListener("online",on)})}
function sheet(l){ask(l.href,function(r){if(r.ok){var c=l.cloneNode();c.again=1;l.replaceWith(c)}},1)}
function here(){return r=r||document.querySelector(".reader")}
function page(u){here();if(!w){w=1;ask(u,again,1)}}
function again(){
if(window.__readerRuns||!here())return;
try{var c=+sessionStorage.getItem("${key}");if(c<${RELOADS}){sessionStorage.setItem("${key}",c+1);location.reload()}}catch(e){}}
addEventListener("error",function(e){
var t=e.target,u=t.src||t.href;
if(window.__readerRuns||!/\\/_next\\/static\\//.test(u))return;
if(t.rel==="stylesheet"){if(!t.again)sheet(t)}
else if(t.tagName==="SCRIPT"&&t.hasAttribute("async"))page(u)
},true);
document.querySelectorAll('link[rel="stylesheet"][href^="/_next/static/"]').forEach(function(l){
try{if(!l.sheet||l.sheet.cssRules.length)return}catch(e){}
sheet(l);addEventListener("load",function(){setTimeout(page,${START_MS},l.href)})})
})()`;

/** Inert when React renders it on the client, as [ReaderBoot] is. */
export function ReaderRecover() {
  return (
    <script
      type={typeof window === "undefined" ? "module" : "text/plain"}
      async
      suppressHydrationWarning
      // biome-ignore lint/security/noDangerouslySetInnerHtml: written here, with only this file's constants in it.
      dangerouslySetInnerHTML={{ __html: typeof window === "undefined" ? script() : "" }}
    />
  );
}
