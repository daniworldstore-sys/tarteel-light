# R8 / ProGuard — keep Room + DataStore working after shrinking.
-keep class com.tarteel.light.data.local.** { *; }
-keep class androidx.room.** { *; }
-dontwarn androidx.room.**
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *
