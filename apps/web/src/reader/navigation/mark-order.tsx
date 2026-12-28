import { ArrowDownUp } from "lucide-react";
import { useTranslations } from "next-intl";
import {
  AppMenuContent,
  AppMenuRadioItem,
  Menu,
  MenuRadioGroup,
  MenuTrigger,
} from "@/components/menu";
import type { MarkGroup, MarkOrder } from "./mark-groups";
import { date } from "./saved";
import "../annotations/annotations.css";
import "./mark-order.css";

const orders = [
  ["newest", "orderNewest"],
  ["mushaf", "orderMushaf"],
  ["color", "orderColor"],
] as const;

/** The order of a list, behind a button that is tinted while it is not the usual one. */
export function MarkOrderMenu({
  label,
  order,
  colored,
  onChange,
}: {
  label: string;
  order: MarkOrder;
  /** Whether a row has a colour: without one, that order would change nothing. */
  colored: boolean;
  onChange: (order: MarkOrder) => void;
}) {
  const t = useTranslations("Navigation");
  const current = orders.find(([name]) => name === order) ?? orders[0];
  return (
    <Menu>
      <MenuTrigger
        className="icon-btn mark-order ms-auto"
        aria-label={`${label}: ${t(current[1])}`}
        title={label}
        data-changed={order === "newest" ? undefined : ""}
      >
        <ArrowDownUp aria-hidden="true" />
      </MenuTrigger>
      <AppMenuContent side="bottom" align="end" className="w-52 rounded-2xl p-1.5">
        <MenuRadioGroup value={order} onValueChange={(value) => onChange(value as MarkOrder)}>
          {orders
            .filter(([name]) => name !== "color" || colored)
            .map(([name, text]) => (
              <AppMenuRadioItem key={name} value={name} closeOnSelect className="min-h-11 ps-3">
                {t(text)}
              </AppMenuRadioItem>
            ))}
        </MenuRadioGroup>
      </AppMenuContent>
    </Menu>
  );
}

/** The name of a local day, given by its number (days.ts), as `markGroups` heads the rows of that day. */
function dayName(day: number) {
  const utc = new Date(day * 86400000);
  return date.format(new Date(utc.getUTCFullYear(), utc.getUTCMonth(), utc.getUTCDate()));
}

export function MarkHeading({
  group,
  today,
}: {
  group: Pick<MarkGroup<unknown>, "day" | "color">;
  /** The number of the local day (days.ts), which the list follows past midnight. */
  today: number;
}) {
  const t = useTranslations("Navigation");
  const a = useTranslations("Annotations");
  if (group.day !== undefined) {
    const name =
      group.day === dayName(today)
        ? t("today")
        : group.day === dayName(today - 1)
          ? t("yesterday")
          : group.day;
    return <h3>{name}</h3>;
  }
  if (group.color === undefined) return null;
  return (
    <h3 data-color={group.color ?? undefined}>
      {group.color && (
        <span aria-hidden="true" className="size-3 rounded-full bg-[var(--mark-ink)]" />
      )}
      {group.color ? a(group.color) : t("noColor")}
    </h3>
  );
}
