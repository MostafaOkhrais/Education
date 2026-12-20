# كيف بننزّل نسخة جديدة

## 1. مفتاح التوقيع (مرة وحدة)

الـ APK بنوقّعه بمفتاح خاص **ممنوع يتحط عالريبو أبداً** (`release/` و`*.jks` موجودين في `.gitignore`).

```
release/thamara-release.jks
release/keystore.properties     # storeFile, storePassword, keyAlias, keyPassword
```

خلّي نسخة احتياطية من الملفين بمكان آمن. لو ضاع المفتاح ما رح تقدر تنزّل تحديثات تتثبّت فوق النسخ اللي عند الناس.

## 2. غيّر رقم الإصدار

في `app/build.gradle`: كبّر `versionCode` (رقم بيزيد كل مرة) وغيّر `versionName`.

## 3. البناء والفحص

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
aapt2 dump badging app/build/outputs/apk/release/app-release.apk | head -1   # تأكد من الحزمة tech.thamara.jamiati والأرقام
apksigner verify app/build/outputs/apk/release/app-release.apk
```

سمّي الملف `jamiati-thamara-<versionName>.apk` واحسب `sha256sum`.

## 4. الرفع عالموقع

1. ارفع الـ APK على `https://thamara.tech/app/`.
2. عدّل `site/app/version.json` (`versionCode`, `versionName`, `url`, `notes_ar`, `notes_en`) وارفعه على `https://thamara.tech/app/version.json`.

التطبيق بيفحص هاد الملف كل 3 ساعات، ولو `versionCode` فيه أكبر من اللي مثبّت بيطلع إشعار ونافذة (مرة لكل نسخة) وكرت بالصفحة الرئيسية. الرابط لازم يكون `https`.

لو بدك تجبر الناس تحدّث (مثلاً لإصلاح مشكلة كبيرة) خلّي `minVersionCode` = رقم النسخة الجديدة، وهيك النافذة ما بتتسكّر عند النسخ الأقدم. خليه `0` للتحديث العادي.

لإضافة جامعة أو لوقو بدون نسخة جديدة شوف [UNIVERSITIES.md](UNIVERSITIES.md).

## 5. بعد ما تخلّص

ضيف سطر في `CHANGELOG.md` مع SHA-256 وارفع التعديلات.
