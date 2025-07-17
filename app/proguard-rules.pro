# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep entity and model classes used by Room/Media3 serialization
-keep class com.codetaker.ammusic.models.** { *; }