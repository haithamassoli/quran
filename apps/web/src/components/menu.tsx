"use client";

/**
 * The app's dropdown menu: @ui-sdk's Menu, dressed as the menus were before (a rounded card in the popover colour
 * that grows from its trigger, the item under the finger or the keys tinted). The library gives it the menu roles,
 * the arrow keys, typeahead, the outside press and Escape, and focus back on the trigger. It opens in the browser's
 * top layer in place, so no portal: the reader's keys still find it as `[role="menu"]` and leave it alone.
 *
 * An item runs on `onSelect`, not `onClick`: the library calls it for Enter and Space too.
 */

import { cn } from "@aywabayan/ui/lib/utils";
import {
  MenuContent,
  MenuGroupLabel,
  MenuItem,
  MenuItemIndicator,
  MenuRadioItem,
} from "@ui-sdk/react/menu";
import { CheckIcon } from "lucide-react";
import type { ComponentProps, ReactNode } from "react";

export { Menu, MenuGroup, MenuRadioGroup, MenuTrigger } from "@ui-sdk/react/menu";

export function AppMenuContent({
  className,
  sideOffset = 4,
  ...props
}: ComponentProps<typeof MenuContent>) {
  return (
    <MenuContent
      sideOffset={sideOffset}
      className={cn(
        "app-menu max-h-(--available-height) min-w-32 overflow-y-auto rounded-lg bg-popover p-1 text-popover-foreground shadow-md ring-1 ring-foreground/10",
        className,
      )}
      {...props}
    />
  );
}

const item =
  "relative flex cursor-default items-center gap-1.5 rounded-md px-1.5 py-1 text-sm outline-hidden select-none data-highlighted:bg-accent data-highlighted:text-accent-foreground data-highlighted:**:text-accent-foreground data-disabled:pointer-events-none data-disabled:opacity-50 [&_svg]:pointer-events-none [&_svg]:shrink-0 [&_svg:not([class*='size-'])]:size-4";

export function AppMenuItem({ className, ...props }: ComponentProps<typeof MenuItem>) {
  return <MenuItem className={cn(item, className)} {...props} />;
}

/** A choice of a radio group, ticked at its end while chosen. */
export function AppMenuRadioItem({
  className,
  children,
  ...props
}: Omit<ComponentProps<typeof MenuRadioItem>, "children"> & { children: ReactNode }) {
  return (
    <MenuRadioItem className={cn(item, "pe-8", className)} {...props}>
      <span className="pointer-events-none absolute end-2 flex items-center justify-center">
        <MenuItemIndicator>
          <CheckIcon aria-hidden="true" />
        </MenuItemIndicator>
      </span>
      {children}
    </MenuRadioItem>
  );
}

export function AppMenuLabel({ className, ...props }: ComponentProps<typeof MenuGroupLabel>) {
  return (
    <MenuGroupLabel
      className={cn("px-1.5 py-1 text-xs font-medium text-muted-foreground", className)}
      {...props}
    />
  );
}
