/**
 * The bar while a page's tajweed colours load, or the message when they could not be, over the foot of the page.
 * Its own module, small, because the mushaf also shows the failure when the tajweed code itself did not load
 * (mushaf.tsx), and that code cannot be the one to say so.
 */
import { X } from "lucide-react";
import { useTranslations } from "next-intl";
import "./status.css";

export type TajweedStatusKind = "loading" | "failed" | "unsupported";

export function TajweedStatus({
  status,
  retry,
  dismiss,
}: {
  status?: TajweedStatusKind;
  retry: () => void;
  dismiss: () => void;
}) {
  const t = useTranslations("Tajweed");
  const close = useTranslations("Reader")("close");
  if (!status) return null;
  if (status === "loading")
    return <div className="tajweed-progress" role="progressbar" aria-label={t("loading")} />;
  return (
    <div className="tajweed-status" role="status">
      <p className="min-w-0 flex-1">{t(status === "failed" ? "failed" : "unsupported")}</p>
      {status === "failed" && (
        <button type="button" className="tajweed-action" onClick={retry}>
          {t("retry")}
        </button>
      )}
      <button type="button" className="tajweed-close" aria-label={close} onClick={dismiss}>
        <X aria-hidden="true" className="size-5" />
      </button>
    </div>
  );
}
