/**
 * «ما الجديد»: what came since the visit that closed the tour, once, over the page. A split point of its own
 * (features.ts), as the tour is; a new reader has met it all there. Each row opens what it tells of.
 */
import { BookOpenCheck, CalendarCheck, Cloud, type LucideIcon } from "lucide-react";
import { useTranslations } from "next-intl";
import { hasAccount, server } from "@/account/present";
import { Lead, Row, Rows } from "./hifz/parts";
import { Sheet } from "./sheet";
import "./hifz/hifz.css";

type Place = "wird" | "hifz" | "account";

const items: { place: Place; icon: LucideIcon; title: "Wird" | "Hifz" | "Account" }[] = [
  { place: "wird", icon: BookOpenCheck, title: "Wird" },
  { place: "hifz", icon: CalendarCheck, title: "Hifz" },
  { place: "account", icon: Cloud, title: "Account" },
];

export function News({ onClose, onOpen }: { onClose: () => void; onOpen: (place: Place) => void }) {
  const t = useTranslations();
  // Not to a reader who has an account, nor where the site has no server for one.
  const offered = items.filter(
    ({ place }) => place !== "account" || (server !== undefined && !hasAccount()),
  );
  return (
    <Sheet title={t("News.title")} onClose={onClose}>
      <div className="p-4">
        <Rows>
          {offered.map(({ place, icon: Icon, title }) => (
            <Row
              key={place}
              title={t(`${title}.title`)}
              detail={t(`News.${place}`)}
              start={
                <span className="grid size-11 shrink-0 place-items-center rounded-2xl bg-primary-container text-primary">
                  <Icon className="size-5.5" aria-hidden="true" />
                </span>
              }
              end={<Lead />}
              onClick={() => onOpen(place)}
            />
          ))}
        </Rows>
      </div>
    </Sheet>
  );
}
