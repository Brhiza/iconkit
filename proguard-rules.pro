# Keep all AndroidManifest components (including inner ContentProvider).
-keep class com.alice.toast.MainActivity { *; }
-keep class com.alice.toast.MainActivity$IconProvider { *; }
-keep class com.alice.toast.UpdateActivity { *; }
-keep class com.alice.toast.Updates { *; }
-keep class com.alice.toast.UpdateProvider { *; }
-keep class com.alice.toast.FeedbackProvider { *; }
-keepclassmembers class com.alice.toast.R$drawable {
    public static int *;
}
