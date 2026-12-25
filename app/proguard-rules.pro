# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep line numbers & file names so Crashlytics can symbolicate stack traces
# (mapping.txt is uploaded automatically by the Firebase Crashlytics Gradle plugin).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Firestore's toObjects() fills these classes by reflection, generic map fields included.
-keepattributes Signature,InnerClasses,EnclosingMethod
-keep class app.quranhub.core.data.model.** { *; }
