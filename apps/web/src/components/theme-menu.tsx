"use client";

import { buttonVariants } from "@aywabayan/ui/components/button-variants";
import { SunMoon } from "lucide-react";
import { useTheme } from "next-themes";
import { useEffect, useRef } from "react";
import { useFirstTranslations } from "@/i18n/use-first";
import {
  AppMenuContent,
  AppMenuLabel,
  AppMenuRadioItem,
  Menu,
  MenuGroup,
  MenuRadioGroup,
  MenuTrigger,
} from "./menu";
import { isThemeOption, THEME_OPTIONS } from "./theme-provider";

/**
 * The button of the site header that opens the choice of theme (theme-switcher.tsx). It takes over what the button it
 * replaces was left with: the focus, which would go to nothing with it, and a press ([pressed]), done again on this
 * one, so that the menu opens as it always does, with the focus in it.
 */
export function ThemeMenu({ focused, pressed }: { focused: boolean; pressed: boolean }) {
  const t = useFirstTranslations("Header");
  const button = useRef<HTMLButtonElement>(null);
  const left = useRef({ focused, pressed });
  useEffect(() => {
    if (left.current.focused) button.current?.focus();
    if (left.current.pressed) button.current?.click();
    left.current = { focused: false, pressed: false };
  }, []);
  const { theme, setTheme } = useTheme();

  return (
    <Menu>
      <MenuTrigger
        ref={button}
        className={buttonVariants({ variant: "ghost", size: "icon-lg" })}
        aria-label={t("theme")}
      >
        <SunMoon aria-hidden="true" />
      </MenuTrigger>
      <AppMenuContent align="end" className="w-44 rounded-lg p-1">
        <MenuGroup>
          <AppMenuLabel>{t("theme")}</AppMenuLabel>
          <MenuRadioGroup
            value={theme ?? null}
            onValueChange={(value) => {
              if (isThemeOption(value)) {
                setTheme(value);
              }
            }}
          >
            {THEME_OPTIONS.map((option) => (
              <AppMenuRadioItem key={option} value={option} className="py-1.5">
                {t(`themeOptions.${option}`)}
              </AppMenuRadioItem>
            ))}
          </MenuRadioGroup>
        </MenuGroup>
      </AppMenuContent>
    </Menu>
  );
}
