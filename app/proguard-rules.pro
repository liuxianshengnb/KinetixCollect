-keep class com.kinetix.collect.data.local.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public ** *();
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn kotlinx.coroutines.**
