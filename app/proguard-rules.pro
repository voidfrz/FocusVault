# Keep Room database & entities intact under R8
-keepclassmembers class * extends androidx.room.RoomDatabase {
    void <init>();
}
-keep class com.focusvault.wallet.data.local.entity.** { *; }
-keep class com.focusvault.wallet.data.local.Converters { *; }

# Keep enum names used by Room TypeConverters
-keepclassmembers enum com.focusvault.wallet.data.local.entity.TransactionType {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
