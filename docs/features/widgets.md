---
paths:
  - "shared/ui/src/{commonMain,iosMain}/kotlin/widgets/*.kt"
  - "shared/ui/src/commonMain/kotlin/listening/ListeningWidgets.kt"
  - "shared/ui/src/commonMain/kotlin/reminders/{LiveActivities,ReminderDigits,WidgetPreview}.kt"
  - "shared/ui/src/commonMain/kotlin/settings/{Widget*,*WidgetGallery,LiveActivitySettings}.kt"
  - "shared/ui/src/{androidMain,iosMain}/kotlin/listening/RecitationWidgetHost.*.kt"
  - "apps/android/src/main/kotlin/**/widgets/*.kt"
  - "apps/android/src/main/kotlin/**/{ListeningWidget*,ReadingWidget*,WirdWidget*,BookmarkGrid}.kt"
  - "apps/android/src/main/kotlin/**/reminders/{NextPrayerWidget,PrayerTimetable,Widgets}.kt"
  - "apps/android/src/main/res/xml*/widget_*.xml"
  - "apps/ios/Widgets/*.swift"
  - "apps/ios/WidgetData/*.swift"
  - "apps/ios/iosApp/{ReadingWidgets,RecitationWidgets,WidgetLookStore,WirdWidgets,WorshipActivities}.swift"
---

# Widgets and Live Activities

Widgets for the home screen and the Lock Screen, Android and iOS only. «الإعدادات» › «أدوات الشاشة الرئيسية» shows
each with the reader's own data, or an example of what was not begun, and is where they are added and their looks
chosen.

| Widget | Android: default (least) | iOS | Its buttons, with the app closed |
| --- | --- | --- | --- |
| «مواقيت الصلاة» | 4×2 (2×1) | small, medium | |
| «الصلاة القادمة» | 2×2 (2×1); lock screen too | Lock Screen only | |
| «ذكر اليوم», «دعاء اليوم» | 3×2 (2×1) | small, medium | |
| «المسبحة» | 2×2 (2×1) | small, medium; iOS 17 | + counts, in rounds of 33 |
| «الفواصل» | 4×2 (2×1) | small, medium | |
| «وردي» | 4×2 (2×2) | small, medium, large, Lock Screen; iOS 17 | [one for each wird](#وردي) |
| «ورد واحد» | «وردي» itself | small, medium, large, Lock Screen; iOS 17 | the same, for one wird |
| «ورد الحفظ» | 3×2 (2×2) | small, medium | |
| «آية اليوم» | 4×2 (4×2) | small, medium | |
| «غلاف التلاوة» | 2×2 (2×2) | small; iOS 17 | play or pause |
| «شريط التلاوة» | 4×2 (4×2) | medium; iOS 17 | also the surah before and after |
| «مسرح التلاوة» | 4×4 (4×4) | large; iOS 17 | the same |

On iOS the last three are the sizes of one widget, «مشغّل التلاوة». iOS 16 has only the widgets without buttons.

## What they show without the app

- To draw itself a widget opens no database. Only «آية اليوم» on Android needs the data pack, for the font of the
  mushaf; on iOS the app draws its pictures beforehand.
- The prayers, the dhikr and the dua turn at midnight of the prayer city; «وردي», «ورد الحفظ» and «آية اليوم» at
  midnight of the phone.
- The app writes 40 days ahead: on iOS for all but the ayah, on Android for the two wirds alone. After that the widget
  asks to open the app.
- A tap on a bookmark leads to where that bookmark is by then.
- The tasbih in the app's settings and on the home screen is one count.
- **Players.** Play starts where the reader left off, without opening the app. Play and pause are separate commands: a
  pause button left by an app that ended starts nothing. Before the first and after the last surah of the voice there
  is one only while the listening is shuffled.

## «وردي»

- + adds a page or five minutes, also after the day is done. − takes back only what was added by hand that day, never
  what was read in the app. A surah has a mark in their place.
- A wird that is done goes below those still to read. A wird of another day is named with its day.
- A copy can show one wird alone: on Android in its settings, on iOS as a widget of its own, because iOS stops drawing
  the placed copies of a widget whose settings change their type.
- A tap on a wird goes on reading it. Without a wird the widget opens the ready ones.
- The Lock Screen has no buttons: they would ask to unlock the phone first.
- Android writes to the record at once. iOS counts apart, and the app takes in the last 40 days when it opens or
  refreshes in the background: each count only grows, so taking it in twice adds nothing.

## Looks

- A look belongs to a kind of widget, all its copies together, and is not in the backup file. By default it follows
  the theme of the app, but is light or dark as the phone is, not as the app is.
- The players keep the colours of their surah and offer only the digits. «الفواصل», «آية اليوم», the dhikr and the dua
  offer no digits.
- «شكل الأرقام» sets every widget and the prayer times at once, over what each had.
- Android before 12 has the app's green and offers only the digits. From 12 there are also the colours of the
  wallpaper, «الشفافية», and the same choices from a long press on a placed widget.
- On iOS 17 and later, editing a placed widget changes that copy alone; what was not edited follows the app.
- «التحديث المباشر» is the ticking clock of the city on Android (off at first) and the countdown on iOS (on at first).
  «الصلاة القادمة» on Android always counts down.

## Adding one

- Android opens the launcher's own dialog, and says that the widget was added only once it is placed. iOS cannot place
  a widget from an app, nor can some launchers: there the button gives the steps.
- The kind of a widget on iOS and its receiver on Android must keep their names, or placed widgets disappear. That is
  why the code of «ورد الحفظ» is still called `wird`.
- On iOS the app and the extension need the same App Group, also when signing for a phone.

## Live Activities (iOS)

- «العدّ التنازلي للصلاة القادمة» (iOS 26, off at first) puts a card on the Lock Screen half an hour before each of
  the next prayers, five at most. At the prayer time the card offers the tasbih.
- «تسبيح بعد الصلاة» (iOS 17) starts that counter at once, whatever the time.
- iOS takes new cards only while the app is open or a button of a card is pressed. One the reader swiped away stays
  away.

## Check

- Kill the app, then press every button, and + and − of one wird quickly after each other. End the app while it recites and press the pause it left.
- Resize between the smallest and the largest, turn the phone, and set the largest text: nothing is cut or empty.
- Night mode and a new wallpaper with the app closed; on iOS a tinted and a clear Home Screen: done and left still
  differ.
- After Isha «مواقيت الصلاة» marks tomorrow's Fajr, with tomorrow's time, in the place of today's.
- Two copies on iOS, one edited: a change in the app reaches only the other.
- Update over an older version: placed widgets stay and show today.
- No wird, no plan, no bookmark: each says what to do.
