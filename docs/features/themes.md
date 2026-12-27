---
paths:
  - "shared/ui/src/commonMain/kotlin/designsystem/theme/{AyWaBayanTheme,*Colors,Surfaces,Contrast}.kt"
  - "shared/ui/src/{commonMain,androidMain,iosMain}/kotlin/designsystem/theme/SystemAppearance*.kt"
  - "shared/ui/src/commonMain/kotlin/pack/Ornament*.kt"
  - "shared/ui/src/commonMain/kotlin/settings/OrnamentStyleGrid.kt"
  - "shared/core/src/commonMain/kotlin/mushaf/{Frame*,PaintedFrames}.kt"
  - "shared/data/src/commonMain/kotlin/settings/{OrnamentStyle,ThemeMode}.kt"
  - "apps/web/src/reader/ornaments/**"
  - "apps/web/src/app/api/mushaf/frames/**"
  - "apps/web/src/components/theme-*.tsx"
  - "apps/web/src/reader/theme-choice.tsx"
  - "apps/web/src/app/globals.css"
---

# Themes

Two choices in «الإعدادات» › «المظهر والألوان», on the phones and the web: the background, and «السمة», the colours of
the mushaf's frames and mostly of the whole app. They stay on the device and travel in the backup, not in the account.

## The backgrounds

| Background | How to get it |
| --- | --- |
| light | «فاتح». Cream, or a hint of the colour of «السمة» |
| cream | «خلفية كريمية للمظهر الفاتح», offered only in a «السمة» whose light page is not cream already |
| white | «خلفية بيضاء للمظهر الفاتح» |
| dark | «داكن» |
| black | «خلفية سوداء للمظهر الداكن» |

- «حسب النظام», the choice at first, follows the system; «فاتح» and «داكن» ignore it.
- Cream and white turn each other off. Black is a choice of its own and waits for the dark theme, as they wait for the
  light one.
- White, cream and black colour the whole app, not the page alone. Not every surface turns white or black: cards,
  menus and dialogs would lose their edges.

## «السمة»

- «السمة الخضراء» (at first) and «السمة الأصلية» change only the frames of the page and what is written beside them.
  The app keeps its cream and charcoal.
- The others colour all of it. «السمة الزرقاء الذهبية» has a lapis accent by day and a gold one by night,
  «السمة السوداء الذهبية» bronze and gold. Both have a cream page by day.
- In those two the selected and the recited ayah are not gold, which would read as a favorite or a yellow bookmark.
- In «السمة الحمراء» «حذف» is an orange red, to be told from the wine red of the buttons.

## Where a theme does not reach

- **Colours with a meaning** are the same in every theme: bookmarks, favorites and notes, highlights, the tajweed
  rules.
- **The listening mode** and its sheets wear the surah's colours ([listening.md](listening.md)); «القارئ والسرعة»
  opened from the mushaf keeps the theme.
- **A shared picture** follows «السمة» and a light or dark of its own, never white, cream or black.
- **The phones** show their notifications and the first frame of a launch in the app's own colours. The web names the
  theme before its first paint, so a flash of the default there is a bug.
- **The widgets** follow «السمة» unless they were given a look of their own ([widgets.md](widgets.md)). The app's icon
  is chosen apart ([settings.md](settings.md)).

## Two copies of the colours

- The values are written twice, in Kotlin (`shared/ui/.../designsystem/theme`) and in the web's
  [ornaments](../../apps/web/src/reader/ornaments). A test of the web compares them, and one of the phones holds the
  contrast, so change both sides together.
- The stored names of the themes never change.
- The pack has only the brown frames. The apps and the web's server paint the others from its **day** frames, by night
  too, and know each part of a drawing by its exact colour. Other frames in a new pack can therefore come out wrong
  without an error.

## Check

- On white and on black, every card, menu, dialog and bar can be told from what lies behind it.
- An ayah that is selected, one that is recited, a favorite and one with a yellow bookmark, in the two gold themes.
- After a change of the frames or the pack: page 604, in each «السمة», on every background.
- With «حسب النظام», switch the system while the app is open.
- Write down the settings found on a shared device, and set them back.
