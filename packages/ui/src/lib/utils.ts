/**
 * Class-name joining with Tailwind conflict resolution. `cn` is the shadcn/ui package that
 * replaces the older clsx + tailwind-merge pair; components added by the shadcn CLI import it
 * directly, application code imports it from here.
 */
export { cn } from "cn";
