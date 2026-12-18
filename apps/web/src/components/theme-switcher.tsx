"use client";

import { buttonVariants } from "@aywabayan/ui/components/button";
import { SunMoon } from "lucide-react";
import { useTranslations } from "next-intl";
import { useTheme } from "next-themes";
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

export function ThemeSwitcher() {
  const t = useTranslations("Header");
  const { theme, setTheme } = useTheme();

  return (
    <Menu>
      <MenuTrigger
        className={buttonVariants({ variant: "ghost", size: "icon-lg" })}
        aria-label={t("theme")}
      >
        <SunMoon aria-hidden="true" />
      </MenuTrigger>
      <AppMenuContent align="end" className="w-44">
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
