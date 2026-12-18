# إصدار نسخة جديدة

## 1. مفتاح التوقيع (مرة واحدة)

الـ APK يُوقَّع بمفتاح خاص **لا يُرفع على الريبو أبداً** (`release/` و`*.jks` في `.gitignore`).

```
release/thamara-release.jks
release/keystore.properties     # storeFile, storePassword, keyAlias, keyPassword
```

احفظ نسخة احتياطية من الملفين في مكان آمن. إذا ضاع المفتاح لن تقدر تصدر تحديثات تتثبّت فوق النسخ الموجودة.

## 2. رفع رقم الإصدار

في `app/build.gradle`: زد `versionCode` (رقم صحيح يزيد كل إصدار) وغيّر `versionName`.

## 3. البناء والتحقق

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
aapt2 dump badging app/build/outputs/apk/release/app-release.apk | head -1   # الحزمة tech.thamara.jamiati والأرقام
apksigner verify app/build/outputs/apk/release/app-release.apk
```

سمِّ الملف `jamiati-thamara-<versionName>.apk` واحسب `sha256sum`.

## 4. الرفع على الموقع

1. ارفع الـ APK إلى `https://thamara.tech/app/`.
2. حدّث `site/app/version.json` (`versionCode`, `versionName`, `url`, `notes_ar`, `notes_en`) وارفعه إلى `https://thamara.tech/app/version.json`.

التطبيق يفحص هذا الملف كل 12 ساعة، ويعرض كرت تحديث إذا كان `versionCode` فيه أكبر من المثبّت. الرابط لازم يكون `https`.

## 5. بعد الإصدار

أضف سطراً في `CHANGELOG.md` مع SHA-256، وادفع التعديلات.
