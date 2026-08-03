# Proguard Rules for PDF Scanner

# Keep ML Kit classes
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }

# Keep Room entities
-keep class com.rafaelpaula.pdfscanner.documents.data.local.** { *; }

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# Kotlin serialization
-keepattributes *Annotation*
-keepclassmembers class ** {
    @com.google.gson.annotations.SerializedName <fields>;
}

# pdfbox-android (com.tom-roush) — overlay signing (S5).
# Ships consumer rules for its reflective font loading; we only silence R8 over the
# desktop/optional classes it references but that don't exist on Android.
-dontwarn java.awt.**
-dontwarn javax.**
-dontwarn org.bouncycastle.**
-dontwarn com.tom_roush.harmony.awt.**
-dontwarn com.gemalto.jp2.**
