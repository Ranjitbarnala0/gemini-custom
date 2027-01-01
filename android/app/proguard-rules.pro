# Gemini Custom R8 / ProGuard Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization
-keepclassmembers class * {
    @kotlinx.serialization.* <fields>;
    @kotlinx.serialization.* <methods>;
}
-keep,includedescriptorclasses class com.ranjit.geminicustom.**$$serializer { *; }
-keepclassmembers class com.ranjit.geminicustom.** {
    *** Companion;
}

# Room Entities & FTS
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Fts4 class *
-dontwarn androidx.room.paging.**

# Ktor / OkHttp
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn kotlinx.atomicfu.**
-dontwarn javax.annotation.**
-dontwarn java.lang.instrument.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Media3
-dontwarn androidx.media3.**
