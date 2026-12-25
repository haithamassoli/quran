/**
 * «الحساب والمزامنة» of Settings: signing in, how the sync stands, and leaving. It shows what actions.ts and the
 * stored account say, and starts them where the reader opened Settings without an account.
 */
import {
  Bookmark,
  BookOpen,
  Check,
  Cloud,
  CloudCheck,
  CloudOff,
  LogOut,
  type LucideIcon,
  NotebookPen,
  RefreshCw,
  Trash2,
  TriangleAlert,
} from "lucide-react";
import { useTranslations } from "next-intl";
import { type ReactNode, useEffect, useState, useSyncExternalStore } from "react";
import { notify } from "@/reader/notice";
import type { SettingId } from "@/reader/settings-catalog";
import { Sheet } from "@/reader/sheet";
import {
  adoptData,
  allSent,
  fillFromAccount,
  leaveForGood,
  signOut,
  startAccount,
  syncNow,
} from "./actions";
import { AppleLogo, GoogleLogo } from "./logos";
import {
  type Account,
  currentAccount,
  goToProvider,
  linkedProviders,
  type Provider,
  subscribeAccount,
  troubleOf,
} from "./session";
import { owner } from "./spaces";
import { lastSync, setStatus, status, syncedKey } from "./status";
import "./account.css";

/** The account, whose data is here and the last sync: all in localStorage, which other tabs write too. */
function subscribe(notify: () => void) {
  const stopAccount = subscribeAccount(notify);
  const stopStatus = status.subscribe(notify);
  function stored({ key }: StorageEvent) {
    if (key === syncedKey) notify();
  }
  window.addEventListener("storage", stored);
  return () => {
    stopAccount();
    stopStatus();
    window.removeEventListener("storage", stored);
  };
}
const nothing = () => undefined;

function online(notify: () => void) {
  window.addEventListener("online", notify);
  window.addEventListener("offline", notify);
  return () => {
    window.removeEventListener("online", notify);
    window.removeEventListener("offline", notify);
  };
}

export function AccountSection({ onClose }: { onClose: () => void }) {
  const account = useSyncExternalStore(subscribe, currentAccount, nothing);
  const whose = useSyncExternalStore(subscribe, owner, nothing);
  const { entering } = useSyncExternalStore(status.subscribe, status.snapshot);
  useEffect(() => startAccount(), []);
  // «اكتملت المزامنة الأولى» is said once: the section shows how things stand when it opens again.
  useEffect(() => () => setStatus({ merged: false }), []);
  if (entering) return <Working />;
  if (!account) return <SignedOut />;
  if (account.token && whose !== undefined && whose !== account.user.id)
    return (
      <>
        <SignedOut />
        <OtherAccount />
      </>
    );
  return <SignedIn account={account} onClose={onClose} />;
}

/** The buttons of both providers, and why the last sign-in came to nothing. */
function SignIn() {
  const t = useTranslations("Account");
  const { refused } = useSyncExternalStore(status.subscribe, status.snapshot);
  const { busy, go, problem } = useProvider();
  const alert = problem ?? (refused === "sign-in" ? t("signInError") : undefined);
  return (
    <div className="account-providers">
      {(["apple", "google"] as const).map((provider) => (
        <button
          key={provider}
          type="button"
          className={`account-btn ${provider}`}
          disabled={busy}
          onClick={() => void go(provider)}
        >
          {provider === "apple" ? <AppleLogo /> : <GoogleLogo />}
          {t(`continue.${provider}`)}
        </button>
      ))}
      {alert && <Alert>{alert}</Alert>}
    </div>
  );
}

/** The way to a provider's page. [busy] lasts until the page is left, and ends when the reader comes back to it. */
function useProvider(linking = false) {
  const t = useTranslations("Account");
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string>();
  useEffect(() => {
    // Back from the provider's page, the browser may show this one as it was left.
    const back = () => setBusy(false);
    window.addEventListener("pageshow", back);
    return () => window.removeEventListener("pageshow", back);
  }, []);
  async function go(provider: Provider) {
    setBusy(true);
    setProblem(undefined);
    setStatus({ refused: undefined });
    try {
      await goToProvider(provider, linking);
    } catch (error) {
      setBusy(false);
      const failed = linking ? "linkError" : "signInError";
      setProblem(t(troubleOf(error) === "offline" ? "connectionError" : failed));
    }
  }
  return { busy, go, problem };
}

const Alert = ({ children }: { children: ReactNode }) => (
  <p role="alert" className="account-alert">
    {children}
  </p>
);

function Badge({ icon: Icon, tone }: { icon: LucideIcon; tone?: "warn" }) {
  return (
    <span className="account-badge" data-tone={tone}>
      <Icon aria-hidden="true" />
    </span>
  );
}

function SignedOut() {
  const t = useTranslations("Account");
  const kept = [
    [Bookmark, "bookmarks", "place"],
    [NotebookPen, "notes"],
    [BookOpen, "record"],
  ] as const;
  return (
    <div className="account">
      <div className="account-card">
        <Badge icon={Cloud} />
        <div>
          <h4 className="account-headline">{t("hero")}</h4>
          <p className="account-text">{t("heroBody")}</p>
        </div>
        <SignIn />
        <p className="account-note text-center">{t("optional")}</p>
      </div>
      <h3>{t("synced")}</h3>
      <ul className="settings-group">
        {kept.map(([Icon, name, more]) => (
          <li key={name}>
            <Icon aria-hidden="true" className="account-icon" />
            <span>
              {t(`kept.${name}`)}
              {more && <small className="block text-muted-foreground">{t(`kept.${more}`)}</small>}
            </span>
          </li>
        ))}
      </ul>
      <p className="account-note px-4">
        {t("notSynced")}{" "}
        <a href="/privacy" className="text-primary underline">
          {t("privacy")}
        </a>
      </p>
    </div>
  );
}

function Person({ name, email }: { name: string; email: string }) {
  return (
    <div className="account-card person">
      <span aria-hidden="true" className="account-initial">
        {Array.from(name.trim() || email)[0]?.toUpperCase()}
      </span>
      <span className="min-w-0">
        {name && (
          <span className="account-name">
            <bdi>{name}</bdi>
          </span>
        )}
        <span className="account-email">
          <bdi dir="ltr">{email}</bdi>
        </span>
      </span>
    </div>
  );
}

/** The first meeting of this browser and the account. How long it takes is not known, so the bar shows no part. */
function Working({ children }: { children?: ReactNode }) {
  const t = useTranslations("Account");
  return (
    <div className="account">
      {children}
      <div className="account-card">
        <Badge icon={RefreshCw} />
        <div>
          <h4 className="account-headline">{t("working")}</h4>
          <p className="account-text">{t("workingBody")}</p>
        </div>
        <div role="progressbar" aria-label={t("sync")} className="account-progress" />
        <p className="account-note">{t("background")}</p>
      </div>
    </div>
  );
}

function SignedIn({ account, onClose }: { account: Account; onClose: () => void }) {
  const t = useTranslations("Account");
  const { trouble, syncing } = useSyncExternalStore(status.subscribe, status.snapshot);
  const at = useSyncExternalStore(subscribe, lastSync, nothing);
  const connected = useSyncExternalStore(online, () => navigator.onLine);
  const [dialog, show] = useState<"leave" | "delete">();
  const person = <Person {...account.user} />;
  const { token } = account;
  if (token && at === undefined && connected && (syncing || !trouble))
    return <Working>{person}</Working>;
  return (
    <div className="account">
      {person}
      <Standing token={token} at={at} connected={connected} onClose={onClose} />
      {/* Offline nobody knows which are linked; back online it is asked again. */}
      {token && connected && <Ways token={token} />}
      <h3>{t("account")}</h3>
      <div className="settings-group">
        <Action
          setting="SIGN_OUT"
          icon={LogOut}
          title={t("signOut")}
          onClick={() => show("leave")}
        />
        {token && (
          <Action
            setting="DELETE_ACCOUNT"
            icon={Trash2}
            title={t("delete")}
            summary={t("deleteSummary")}
            onClick={() => show("delete")}
          />
        )}
      </div>
      {dialog === "leave" && <SignOut onClose={() => show(undefined)} />}
      {dialog === "delete" && <Delete onClose={() => show(undefined)} />}
    </div>
  );
}

function Action({
  setting,
  icon: Icon,
  title,
  summary,
  onClick,
}: {
  setting: SettingId;
  icon: LucideIcon;
  title: string;
  summary?: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      data-setting={setting}
      className={setting === "DELETE_ACCOUNT" ? "text-destructive" : ""}
      onClick={onClick}
    >
      <Icon aria-hidden="true" className="account-icon" />
      <span>
        {title}
        {summary && <small className="block text-muted-foreground">{summary}</small>}
      </span>
    </button>
  );
}

/** How the sync stands: one card, with what the reader can do about it. */
function Standing({
  token,
  at,
  connected,
  onClose,
}: {
  token?: string;
  at?: number;
  connected: boolean;
  onClose: () => void;
}) {
  const t = useTranslations("Account");
  const storageError = useTranslations("Navigation")("storageError");
  const { trouble, merged, syncing } = useSyncExternalStore(status.subscribe, status.snapshot);
  const again = (
    <button
      type="button"
      className="account-btn tonal"
      data-setting="SYNC_NOW"
      disabled={syncing}
      onClick={() => void syncNow()}
    >
      {t("syncNow")}
    </button>
  );
  if (!token)
    return (
      <Card icon={TriangleAlert} tone="warn" title={t("expired")} body={t("expiredBody")}>
        <SignIn />
      </Card>
    );
  if (trouble === "outdated")
    return (
      <Card icon={TriangleAlert} tone="warn" title={t("outdated")} body={t("outdatedBody")}>
        {/* The site is its own newest version: loading it again is the update. */}
        <button type="button" className="account-btn tonal" onClick={() => location.reload()}>
          {t("update")}
        </button>
      </Card>
    );
  if (!connected || trouble === "offline")
    return <Card icon={CloudOff} title={t("offline")} body={t("offlineBody")} />;
  if (trouble === "full")
    return (
      <Card icon={TriangleAlert} tone="warn" title={t("full")} body={t("fullBody")}>
        {again}
      </Card>
    );
  if (trouble)
    return (
      <Card
        icon={TriangleAlert}
        tone="warn"
        title={t("failed")}
        body={trouble === "storage" ? storageError : t("failedBody")}
      >
        {again}
      </Card>
    );
  if (merged)
    return (
      <Card icon={CloudCheck} title={t("merged")} body={t("mergedBody")}>
        <button type="button" className="account-btn fill" onClick={onClose}>
          {t("toMushaf")}
        </button>
      </Card>
    );
  return (
    <Card icon={CloudCheck} title={t("ok")} body={at === undefined ? "" : <LastSync at={at} />}>
      {again}
    </Card>
  );
}

function Card({
  icon,
  tone,
  title,
  body,
  children,
}: {
  icon: LucideIcon;
  tone?: "warn";
  title: string;
  body: ReactNode;
  children?: ReactNode;
}) {
  return (
    <div className="account-card">
      <div role="status" className="account-standing">
        <Badge icon={icon} tone={tone} />
        <div>
          <p className="font-bold">{title}</p>
          <p className="text-sm text-muted-foreground">{body}</p>
        </div>
      </div>
      {children}
    </div>
  );
}

const relative = new Intl.RelativeTimeFormat("ar-u-nu-arab");
/** «قبل دقيقتين»; undefined under a minute. */
function ago(at: number, now: number) {
  const minutes = Math.floor((now - at) / 60_000);
  if (minutes < 1) return undefined;
  if (minutes < 60) return relative.format(-minutes, "minute");
  if (minutes < 24 * 60) return relative.format(-Math.floor(minutes / 60), "hour");
  return relative.format(-Math.floor(minutes / (24 * 60)), "day");
}

function LastSync({ at }: { at: number }) {
  const t = useTranslations("Account");
  const [now, setNow] = useState(Date.now);
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 30_000);
    return () => clearInterval(timer);
  }, []);
  return t("lastSync", { when: ago(at, now) ?? t("now") });
}

/** «طرق الدخول»: which providers lead into the account. Only the server knows: without its answer there is no list. */
function Ways({ token }: { token: string }) {
  const t = useTranslations("Account");
  const [linked, setLinked] = useState<string[] | "asking" | "unknown">("asking");
  const { refused, joining } = useSyncExternalStore(status.subscribe, status.snapshot);
  const { busy, go, problem } = useProvider(true);
  useEffect(() => {
    // Another is being added just now.
    if (joining) return;
    let current = true;
    linkedProviders(token).then(
      (providers) => current && setLinked(providers),
      // The card above says what is wrong with the connection or the session.
      () => current && setLinked("unknown"),
    );
    return () => {
      current = false;
    };
  }, [token, joining]);
  if (linked === "unknown") return null;
  const back =
    refused === "taken" ? t("taken") : refused === "linking" ? t("linkError") : undefined;
  const alert = problem ?? back;
  return (
    <>
      <h3>{t("ways")}</h3>
      <div className="settings-group">
        {(
          [
            ["google", "Google", GoogleLogo],
            ["apple", "Apple", AppleLogo],
          ] as const
        ).map(([provider, name, Logo]) =>
          linked === "asking" || linked.includes(provider) ? (
            <div key={provider}>
              <Logo />
              <span className="flex-1">{name}</span>
              {linked !== "asking" && (
                <span className="account-linked">
                  <Check aria-hidden="true" />
                  {t("linked")}
                </span>
              )}
            </div>
          ) : (
            <button
              key={provider}
              type="button"
              disabled={busy}
              aria-label={t("linkProvider", { provider: name })}
              onClick={() => void go(provider)}
            >
              <Logo />
              <span className="flex-1">{name}</span>
              <span className="font-bold text-primary">{t("link")}</span>
            </button>
          ),
        )}
      </div>
      {alert && <Alert>{alert}</Alert>}
    </>
  );
}

/** Runs one of the answers of a dialog at a time; [failed] is said in it. */
function useAnswer(failed: string) {
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState<string>();
  async function answer(run: () => Promise<void>) {
    setBusy(true);
    setProblem(undefined);
    try {
      await run();
    } catch {
      setProblem(failed);
    }
    setBusy(false);
  }
  return { busy, problem, answer };
}

function SignOut({ onClose }: { onClose: () => void }) {
  const t = useTranslations("Account");
  const cancel = useTranslations("Navigation")("cancel");
  const { busy, problem, answer } = useAnswer(t("eraseError"));
  const [unsent, setUnsent] = useState(false);
  async function erase() {
    // What the account does not have yet would be lost with this copy of it: the reader is told, and asked again.
    if (!unsent && !(await allSent())) return setUnsent(true);
    await signOut({ erase: true });
  }
  return (
    <Sheet title={t("leaveTitle")} onClose={() => !busy && onClose()}>
      <div className="account-dialog">
        <p>{t("leaveBody")}</p>
        {unsent && <Alert>{t("unsent")}</Alert>}
        {problem && <Alert>{problem}</Alert>}
        <button
          type="button"
          className="account-btn fill"
          disabled={busy}
          onClick={() => void answer(() => signOut())}
        >
          {t("leaveKeep")}
        </button>
        <button
          type="button"
          className={`account-btn ${unsent ? "red" : "tonal"}`}
          disabled={busy}
          onClick={() => void answer(erase)}
        >
          {t("leaveErase")}
        </button>
        <button type="button" className="account-btn" disabled={busy} onClick={onClose}>
          {cancel}
        </button>
      </div>
    </Sheet>
  );
}

function Delete({ onClose }: { onClose: () => void }) {
  const t = useTranslations("Account");
  const cancel = useTranslations("Navigation")("cancel");
  const { busy, problem, answer } = useAnswer(t("deleteError"));
  return (
    <Sheet title={t("deleteTitle")} onClose={() => !busy && onClose()}>
      <div className="account-dialog">
        <p>{t("deleteBody")}</p>
        <p>{t("deleteStays")}</p>
        {problem && <Alert>{problem}</Alert>}
        <button
          type="button"
          className="account-btn red"
          disabled={busy}
          onClick={() =>
            void answer(async () => {
              await leaveForGood();
              notify(t("deleted"));
            })
          }
        >
          {t("delete")}
        </button>
        <button type="button" className="account-btn" disabled={busy} onClick={onClose}>
          {cancel}
        </button>
      </div>
    </Sheet>
  );
}

/** Nothing is synced until the reader says whose the data here is. Closing the question leaves the account again. */
function OtherAccount() {
  const t = useTranslations("Account");
  const { busy, problem, answer } = useAnswer(t("eraseError"));
  const leave = () => void answer(() => signOut());
  return (
    <Sheet title={t("otherTitle")} onClose={() => !busy && leave()}>
      <div className="account-dialog">
        <p>{t("otherBody")}</p>
        {problem && <Alert>{problem}</Alert>}
        <button
          type="button"
          className="account-btn fill"
          disabled={busy}
          onClick={() => void answer(adoptData)}
        >
          {t("otherAdd")}
        </button>
        <button
          type="button"
          className="account-btn tonal"
          disabled={busy}
          onClick={() => void answer(fillFromAccount)}
        >
          {t("otherErase")}
        </button>
        <button type="button" className="account-btn" disabled={busy} onClick={leave}>
          {t("otherCancel")}
        </button>
      </div>
    </Sheet>
  );
}
