"use client";

/**
 * The app's dropdown menu: @ui-sdk's Menu, dressed as the menus were before (a rounded card in the popover colour
 * that grows from its trigger, the item under the finger or the keys tinted). The library gives it the menu roles,
 * the arrow keys, typeahead, the outside press and Escape, and focus back on the trigger. It opens in the browser's
 * top layer in place, so no portal: the reader's keys still find it as `[role="menu"]` and leave it alone.
 *
 * An item runs on `onSelect`, not `onClick`: the library calls it for Enter and Space too.
 *
 * Classes are joined as they are: the header and the reader's bars bring this file into every page's first load, and
 * resolving conflicts between Tailwind classes (`cn`) takes 10 KB there. What a caller may set otherwise, the shape
 * of the card and the height of an item, is a default its own class replaces.
 */

import {
  MenuCheckboxItem,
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
  className = "rounded-lg p-1",
  sideOffset = 4,
  ...props
}: ComponentProps<typeof MenuContent>) {
  return (
    <MenuContent
      sideOffset={sideOffset}
      className={`app-menu max-h-(--available-height) min-w-32 overflow-y-auto bg-popover text-popover-foreground shadow-md ring-1 ring-foreground/10 ${className}`}
      {...props}
    />
  );
}

const item =
  "relative flex cursor-default items-center gap-1.5 rounded-md px-1.5 text-sm outline-hidden select-none data-highlighted:bg-accent data-highlighted:text-accent-foreground data-highlighted:**:text-accent-foreground data-disabled:pointer-events-none data-disabled:opacity-50 [&_svg]:pointer-events-none [&_svg]:shrink-0 [&_svg:not([class*='size-'])]:size-4";

export function AppMenuItem({ className = "py-1", ...props }: ComponentProps<typeof MenuItem>) {
  return <MenuItem className={`${item} ${className}`} {...props} />;
}

/** An option of its own, ticked at its end while checked. */
export function AppMenuCheckboxItem({
  className = "py-1",
  children,
  ...props
}: Omit<ComponentProps<typeof MenuCheckboxItem>, "children"> & { children: ReactNode }) {
  return (
    <MenuCheckboxItem className={`${item} pe-8 ${className}`} {...props}>
      <span className="pointer-events-none absolute end-2 flex items-center justify-center">
        <MenuItemIndicator>
          <CheckIcon aria-hidden="true" />
        </MenuItemIndicator>
      </span>
      {children}
    </MenuCheckboxItem>
  );
}

/** A choice of a radio group, ticked at its end while chosen. */
export function AppMenuRadioItem({
  className = "py-1",
  children,
  ...props
}: Omit<ComponentProps<typeof MenuRadioItem>, "children"> & { children: ReactNode }) {
  return (
    <MenuRadioItem className={`${item} pe-8 ${className}`} {...props}>
      <span className="pointer-events-none absolute end-2 flex items-center justify-center">
        <MenuItemIndicator>
          <CheckIcon aria-hidden="true" />
        </MenuItemIndicator>
      </span>
      {children}
    </MenuRadioItem>
  );
}

export function AppMenuLabel(props: ComponentProps<typeof MenuGroupLabel>) {
  return (
    <MenuGroupLabel className="px-1.5 py-1 text-xs font-medium text-muted-foreground" {...props} />
  );
}
