import { httpAction } from "./_generated/server";

/**
 * A page to try the providers' web flow against a development deployment before any app has a sign-in screen. It is
 * served only where `SIGN_IN_TEST=1` is set, which production must not have. It keeps nothing: the session is the
 * cookie Better Auth sets on this origin.
 */
const page = `<!doctype html>
<html lang="ar" dir="rtl">
<meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>تجربة الدخول</title>
<style>:root{color-scheme:light dark}body{font:18px system-ui;max-width:32rem;margin:3rem auto;padding:0 1rem}
button{font:inherit;padding:.7rem 1.2rem;margin-inline-end:.5rem}pre{direction:ltr;white-space:pre-wrap;overflow-wrap:anywhere}</style>
<h1>تجربة الدخول</h1>
<p><button data-provider="google">الدخول بحساب Google</button><button data-provider="apple">الدخول بحساب Apple</button></p>
<pre id="out">…</pre>
<script>
const out = document.getElementById("out");
const show = (value) => { out.textContent = JSON.stringify(value, null, 2); };
for (const button of document.querySelectorAll("button")) button.onclick = async () => {
  const response = await fetch("/api/auth/sign-in/social", {
    method: "POST", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ provider: button.dataset.provider, callbackURL: location.origin + "/sign-in-test", errorCallbackURL: location.origin + "/sign-in-test" }),
  });
  const body = await response.json();
  if (body.url) location.href = body.url; else show({ status: response.status, body });
};
(async () => {
  const error = new URLSearchParams(location.search).get("error");
  if (error) return show({ error });
  const token = await fetch("/api/auth/convex/token");
  if (!token.ok) return show({ signedIn: false });
  const me = await fetch("/api/me", { headers: { Authorization: "Bearer " + (await token.json()).token } });
  show({ signedIn: me.ok, me: await me.json() });
})();
</script>`;

export const signInTestPage = httpAction(async () =>
  process.env.SIGN_IN_TEST === "1"
    ? new Response(page, { headers: { "Content-Type": "text/html; charset=utf-8" } })
    : new Response(null, { status: 404 }),
);
