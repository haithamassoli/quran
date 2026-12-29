---
paths:
  - "shared/core/src/commonMain/kotlin/reminders/*.kt"
  - "shared/core/src/jsMain/kotlin/js/Reminders.kt"
  - "shared/ui/src/commonMain/kotlin/reminders/{AlarmSwitch,DeviceLocator,Planner,Reminders}.kt"
  - "shared/ui/src/commonMain/kotlin/settings/{AlertRows,LocationSheet,MethodSheet,MinutesSheet,Prayer*,Reminder*}.kt"
  - "shared/ui/src/commonMain/kotlin/hifz/PortionReminder.kt"
  - "apps/android/src/main/kotlin/**/reminders/{Alarm*,AndroidReminders,DeviceLocation,Notifications,Reminder*}.kt"
  - "apps/ios/iosApp/{AdhanAlarms,DeviceLocation,LocalReminders,ReminderAlert,ReminderPlan}.swift"
  - "apps/web/src/reader/reminders/*"
  - "apps/web/src/app/api/prayer-cities/route.ts"
  - "apps/web/public/sw.js"
  - "packages/backend/convex/{push,vapid}.ts"
---

# Prayer times, adhan and reminders

Notifications for the prayers, the adhkar, «وردي» and «حفظي», all planned on the reader's own device:
«الإعدادات» › «الإشعارات والأذان», on the web «الإشعارات». Everything is off at first; the first one turned on asks for
the notification access. The rules of the times are written once, in `shared/core`; what is different in a browser is
under [On the web](#on-the-web).

## Prayer times

- They are calculated, in the time zone of the chosen place and not of the phone. The reminders at a fixed hour follow
  that zone too. Amman is the place until the reader chooses one.
- «موقع الجهاز» (on the web «موقعي الحالي») asks for the approximate location, and only when tapped. After that the place is looked up again when
  the app opens and the last fix is some hours old. A city chosen meanwhile wins over a fix still on its way.
- «تلقائي» takes the method of the country. For «موقع الجهاز» that is the country of the nearest city in the phone's
  own time zone, so that a border town keeps its own.
- Where the sun does not rise or set, the day takes the times of latitude 65° on the same meridian.
- «ضبط المواقيت» and «أوقات الإقامة» are per prayer. The corrections move everything that hangs on a prayer: alerts,
  widgets and the adhkar after it.
- With «صلاة الجمعة» (on at first) Dhuhr is called «الجمعة» on Fridays, in the alerts and on the widgets.

## What sounds

- «تذكير قبل الأذان» and «تذكير بالإقامة» follow the prayers chosen. They use «صوت التذكير», not «صوت الأذان».
- The reminders of «وردي» and «حفظي» use «صوت التذكير» as well, or the sound of the device while it is «حسب الذكر»: no
  clip speaks of them. When they come is in [wird.md](wird.md) and [hifz.md](hifz.md).
- Every clip is in the app and under 30 seconds, the limit of iOS ([where they come
  from](../internals/reminder-audio.md)).

## On a silenced phone

Two switches, off at first and independent: one for the prayers, one for the adhkar. «صامت» stays silent whatever they
say, and the reminders of «وردي» and «حفظي» follow neither.

- **Android**, «التنبيه في الوضع الصامت» for each: heard at alarm volume. That of the prayers covers the adhan and the
  reminders before and after it. Do Not Disturb can still block them.
  - The app plays the clip itself, and the notification has a silent channel of its own: Samsung mutes the alarm sound
    of a channel on a silent phone.
  - It needs «السماح بالمنبّهات الدقيقة». Without it the reminder comes late, and on Android 17 mute.
- **iOS, prayers**, «الأذان في الوضع الصامت» (iOS 26 and later): the adhan alone, as a system alarm that repeats until
  it is stopped. The reminders before and after it stay ordinary notifications.
  - The switch stays off until the alarm access is granted, and shows off when it is taken away. An adhan that cannot
    ring as an alarm comes as an ordinary notification.
- **iOS, adhkar**, «إظهار الأذكار أثناء التركيز»: they pass through Focus, but stay mute in silent mode.

## Delivery

- **Android** sets one alarm at a time and needs no visit to the app. After a long delay it delivers only the newest
  reminder of the last hour, never the ones missed. A force-stop ends them until the app is opened.
- **iOS** holds the next 60 notifications, 40 days ahead at most. Opening the app fills them up; the background
  refresh is not guaranteed. With many adhkar a day they last two days or less.
- On Android a reminder leaves the notifications after a quarter of an hour, that of «وردي» at the end of its day.
- A tap opens «الإشعارات والأذان», or «وردي» or «حفظي» for theirs.
- «الأذونات» shows what the system allows, also with every alert off. While a reminder is on and the system blocks
  the notifications, a warning at the top of the page has «السماح», which asks or, once the system no longer lets the
  app ask, opens its settings; «الإعدادات» says it under «الإشعارات والأذان» too. Exact alarms that are
  not allowed get an ordinary row in that place.
- The settings stay on the device: neither in the backup file nor synced. While reading,
  [«عدم الإزعاج أثناء القراءة»](reader.md) can silence the reminders as well.

## On the web

A site cannot wake itself once it is closed, so the plan has two halves. What each reminder says stays in the browser,
and the server ([accounts-server.md](../operations/accounts-server.md#the-reminders-of-the-site)) gets the times alone,
with the address the browser's push service gave it. At each time it sends a push without any content, and the service
worker looks up what to show.

- No account is needed, and what the server has of a browser goes when the last reminder is turned off, when the
  browser refuses a push, or when the plan ends.
- The plan is 40 days, made anew at each visit and whenever a choice, «وردي» or «حفظي» changes. A reader who stays away
  longer gets one last notification that says the reminders stopped.
- What was done on another device is known here only once this browser has synced: until then it still reminds.
- A browser that changes its push address, which is rare, gets no reminders until the next visit.
- Every push has to show something, or the browser takes the permission back. One that finds nothing due shows the last
  reminder again without a sound.
- The browser decides on the sound and on silence, so the sounds, the clips and both switches for a silenced phone are
  missing. So are the buttons of the notification of «وردي».
- An iPhone or iPad gives pushes only to a site on the Home Screen: in Safari the section says how to put it there. Any
  browser without them gets a sentence in the place of the rows.
- Reminders that are on while the browser does not let them through say so over the section and in the directory of the
  settings. «السماح» is there only while the browser can still ask; after a refusal its own settings decide.
- A build without a server or its key has no such section, and neither has the development server a service worker to
  receive a push.

## Check

- On the web, with a production build and a deployment of your own: turn a prayer on, close the site, and wait for it.
  A tap opens the site, or goes to the window that is open. Then turn everything off: the row is gone from `browsers`.
- «تجربة الإشعار» sounds as the real alert would. Try it on a silent phone with each switch on and off, on Android
  also with the app in the background, and on a Samsung if there is one.
- Refuse each access (notifications, exact alarms, alarms on iOS, location), then grant it in the system's settings:
  the page follows on return, and so does what «الإعدادات» says of it.
- Choose a city in another time zone: alerts, widgets and the reminders at a fixed hour move together.
- Turn on 32 adhkar a day on iOS: the prayers still come among the 60.
- The adhan and the iqama within minutes of each other on Android 16 and later: both sound.
