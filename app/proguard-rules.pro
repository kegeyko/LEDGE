# ProGuard / R8 rules for LEDGE
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.ledge.app.** { *; }
-keep class androidx.palette.** { *; }

-keep public class * extends android.app.Service
-keep public class * extends android.service.quicksettings.TileService
-keep public class * extends android.service.notification.NotificationListenerService
-keep public class * extends androidx.core.content.FileProvider
