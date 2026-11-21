# R8 rules for Relic Mosaic Nonograms.
#
# Deliberately short. R8 and the AGP defaults already understand Compose,
# Coroutines, Lifecycle and Play Services; the only things that genuinely
# need a rule here are the types whose *names* are load-bearing at runtime,
# which R8 cannot see from the bytecode.

# --- kotlinx.serialization ----------------------------------------------
# The save file and the bundled content JSON are both deserialised by
# reflection-free generated serializers -- but R8 still has to be told not
# to strip the generated `Companion.serializer()` methods, because nothing
# in the bytecode calls them directly.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class com.clevercorner.relic.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.clevercorner.relic.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.clevercorner.relic.data.**$$serializer { *; }

# --- @Serializable models -----------------------------------------------
# Field *names* are the JSON keys. Obfuscating them would silently change
# the on-disk save format, which is the kind of bug that only shows up as
# "my progress vanished after the Play Store update".
-keepclassmembers @kotlinx.serialization.Serializable class com.clevercorner.relic.** {
    <fields>;
}

# --- Compose ------------------------------------------------------------
# `proguard-android-optimize.txt` plus the Compose artifacts' own bundled
# rules cover this entirely. Listed here only so the next person does not
# add a speculative `-keep class androidx.compose.** { *; }`, which would
# undo most of what enabling R8 just bought.

# --- Crashlytics --------------------------------------------------------
# Without file and line information every release stack trace is a dead end.
# The renamed SourceFile keeps the original file name out of the shipped APK;
# the uploaded mapping file is what turns it back into one in the dashboard.
# Firebase ships its own consumer rules for everything else, so there is
# deliberately no `-keep class com.google.firebase.**` here.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
