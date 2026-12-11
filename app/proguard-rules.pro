# Keep zero-argument constructors for Jetpack Glance ActionCallback implementations
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}
