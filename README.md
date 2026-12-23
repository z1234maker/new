# TAJER SYSTEM

نظام التاجر المطور المتكامل — تطبيق Android وWindows مبني باستخدام Kotlin Multiplatform وCompose Multiplatform.

## البناء

يتم البناء تلقائياً عبر GitHub Actions عند كل push أو يدوياً من تبويب Actions:
- Android: `:composeApp:assembleDebug`
- Windows: `:composeApp:packageMsi :composeApp:packageExe`

تُرفع ملفات APK وMSI وEXE كـ workflow artifacts.

## إعداد Supabase

أضف `SUPABASE_URL` و`SUPABASE_KEY` كخصائص Gradle أو GitHub Actions variables. استخدم مفتاح publishable/anon فقط، ولا تضع service_role في التطبيق.

مخططات قاعدة البيانات وmigrations ليست مرفقة في الأرشيف الأصلي؛ يلزم إضافتها من مشروع Supabase قبل اختبار وظائف البيانات.
