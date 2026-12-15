# EV Speed R8 / ProGuard keep rules

# Keep Room entities, DAOs, and generated database implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.evspeed.app.data.** { *; }

# Keep Android Auto / Car App Library protocol models, services, and callbacks
-keep class androidx.car.app.** { *; }
-keep @androidx.car.app.annotations.CarProtocol class * { *; }
-keep class com.evspeed.app.car.** { *; }
-dontwarn androidx.car.app.**

# Keep WorkManager workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Keep OSMDroid classes used via reflection
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
-dontwarn org.metalev.multitouch.**

# Keep Android components referenced in Manifest / RemoteViews
-keep class com.evspeed.app.EvSpeedApp
-keep class com.evspeed.app.MainActivity
-keep class com.evspeed.app.tracking.LocationTrackingService
-keep class com.evspeed.app.navigation.NavigationNotificationListener
-keep class com.evspeed.app.tile.TripQuickTileService
-keep class com.evspeed.app.widget.EvSpeedWidgetProvider { *; }

# Keep Kotlin metadata for Compose / Coroutines
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
