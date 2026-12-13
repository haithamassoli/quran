<div dir="rtl">

# آي وبيان

العربية · [English](README.en.md)

تطبيق لقراءة القرآن الكريم وتدبّر آياته ومراجعة الحفظ على الويب وأندرويد وiOS. واجهة التطبيق بالعربية، ويعود بك إلى آخر صفحة قرأتها عند فتحه من جديد.

## لقطات من التطبيق

<table>
  <tr>
    <th colspan="2">أندرويد · Samsung Galaxy S23</th>
    <th colspan="2">iOS · محاكي iPhone</th>
  </tr>
  <tr>
    <td width="25%"><img src="docs/screenshots/android-reader.png" alt="صفحة من سورة الكهف مع شريط التنقل بين الصفحات"></td>
    <td width="25%"><img src="docs/screenshots/android-index.png" alt="فهرس السور مع أرقام الصفحات وبدايات الأجزاء"></td>
    <td width="25%"><img src="docs/screenshots/ios-modes.png" alt="قائمة الاختيار بين القراءة والتفسير والحفظ"></td>
    <td width="25%"><img src="docs/screenshots/ios-memorization.png" alt="صفحة في وضع الحفظ تظهر أول ثلاث آيات منها وتخفي الباقي"></td>
  </tr>
  <tr align="center">
    <td>قراءة المصحف</td>
    <td>فهرس السور</td>
    <td>أوضاع القراءة</td>
    <td>مراجعة الحفظ</td>
  </tr>
</table>

## ماذا يمكنك أن تفعل؟

- **القراءة والبحث** — انتقل إلى سورة أو جزء أو صفحة، وابحث بكلمات من آية، وأضف فاصلًا لتعود إلى موضعها لاحقًا.
- **التدبّر** — اضغط مطوّلًا على رقم الآية ثم اختر «المكتبة» للاطّلاع على تفسيرها، أو اختر وضع التفسير لتتابع القراءة مع الكتاب الذي تختاره.
- **مراجعة الحفظ** — أخفِ النص ثم اكشفه كلمةً كلمة أو آيةً آية. اضغط على فراغ لتظهر الكلمة لثانيتين، أو اضغط مرتين لتضع علامة عليها وتراجعها لاحقًا.

## للمساهمين

يشترك تطبيقَا أندرويد وiOS في منطق التطبيق باستخدام Kotlin Multiplatform وفي الواجهة باستخدام Compose Multiplatform.

تحتاج إلى JDK 21 ومنصّة Android SDK 37 لبناء أيّ من التطبيقين. يتطلّب بناء نسخة iOS أيضًا جهاز Mac عليه Xcode 27.

- **الويب** — مع Node.js 26 وpnpm 12 نفّذ <code dir="ltr">pnpm install</code> ثم <code dir="ltr">pnpm dev</code>. يقرأ الخادم الحزمة عند التشغيل. يظلّ فهرس السور متاحًا بدونها.
- **أندرويد** — نفّذ <code dir="ltr">./gradlew :apps:android:assembleDebug</code> من جذر المستودع.
- **iOS** — افتح <code dir="ltr">apps/ios/iosApp.xcodeproj</code> في Xcode وشغّل مخطط <code>iosApp</code>.

**عند البناء من المستودع وحده، ستظهر رسالة تفيد بأن بيانات المصحف غير متوفّرة.** للتجربة، [نزّل حزمة البيانات](https://github.com/haithamassoli/quran/releases/download/data-2026-12-13/quran-pack.zip) وفكّ ضغطها داخل <code dir="ltr">build/quran-pack/</code> قبل بناء التطبيق. راجع [دليل التطوير بالإنجليزية](DEVELOPMENT.md) لإعداد البيئة وتشغيل الاختبارات والتعرّف إلى بنية المشروع.

## مصادر المحتوى

نستخدم بيانات من تطبيقَي «سورة» و«آية» بإذن من أصحابها، جزاهم الله خيرًا. [تفاصيل الحزمة](tools/quran-data/README.md)

</div>
