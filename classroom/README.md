# ثمرة كلاسروم (مشروع منفصل، تجريبي)

نفس فكرة «جامعتي ـ ثمرة» بس لـ **Google Classroom**: الطالب بيدخل بحساب جامعته، وبيشوف واجباته (متاحة ومتأخرة)، الامتحانات والاختبارات القريبة، إعلانات المواد، وبيجيله ملخص كل صبح الساعة 8.

هاد مشروع لحاله (مجلد `classroom/`) ومش مربوط بتطبيق جامعتي. لاحقاً بنقدر ندمجهم، وكتبت الكود بنفس البنية (`Ui`, `Store`, `Remind`) عشان الدمج يكون سهل.

## كيف بيشتغل
- الدخول OAuth + PKCE بمتصفح الجهاز. التطبيق ما بيشوف كلمة السر.
- صلاحيات قراءة فقط: المواد، واجباتي، حالة تسليمي، الإعلانات.
- التوكن مشفّر بـ Android Keystore، وكل البيانات على الجهاز. ما في سيرفر.
- بدون أي مكتبة خارجية، ومش لازم Google Play Services.
- «امتحان» مش نوع بالكلاسروم، فبنكتشفه من كلمات بعنوان الواجب (امتحان، اختبار، كويز، midterm, final, exam, quiz, test).

## إعداد Google Cloud (مرة وحدة)
1. `console.cloud.google.com` ← مشروع جديد.
2. **APIs & Services ← Library** ← فعّل **Google Classroom API**.
3. **OAuth consent screen**: External، اسم التطبيق، إيميل الدعم، رابط الخصوصية، نطاق `thamara.tech`.
   الصلاحيات (readonly): `classroom.courses.readonly`، `classroom.coursework.me.readonly`، `classroom.student-submissions.me.readonly`، `classroom.announcements.readonly`.
   ضيف إيميلات الاختبار في **Test users** (حتى 100) لحد ما Google توثّق التطبيق.
4. **Credentials ← OAuth client ID** نوع **Android**:
   - Package name: `tech.thamara.classroom`
   - SHA-1 لمفتاح التوقيع (نفس مفتاح ثمرة): `9C:8D:DE:45:FA:EF:1F:1B:BB:57:3D:FD:A7:26:92:BF:28:39:9A:29`
   - لو بدك تجرّب نسخة debug لازم تضيف SHA-1 تبعها كمان (`./gradlew signingReport`).
5. حط الـ Client ID بـ `gradle.properties`:
   ```
   clientId=1234567890-abcdef.apps.googleusercontent.com
   ```

## بناء وتجربة
```
cd classroom
export ANDROID_HOME=/opt/android-sdk
./gradlew :app:assembleRelease        # الـ APK: app/build/outputs/apk/release/
./gradlew :app:testDebugUnitTest      # اختبارات + صور الشاشات
```
ما بنقدر نجرّب الدخول على Classroom حقيقي بدون Client ID وحساب جامعة، فالتجربة الأخيرة لازم تكون على جهاز.

## المخاطر المعروفة
- إدارة الجامعة ممكن تمنع التطبيقات الخارجية بإعدادات Workspace.
- قبل توثيق Google بيطلع تحذير «تطبيق غير موثّق» وفي سقف 100 مستخدم.
- الكلاسروم ما فيه جدول محاضرات، فالتطبيق للواجبات والإعلانات والامتحانات.
