# Keep ML Kit Subject Segmentation classes
-keep class com.google.mlkit.vision.segmentation.** { *; }
-keep class com.google.android.gms.common.moduleinstall.** { *; }

# Keep WallpaperService entry points
-keep class com.depthclock.wallpaper.service.DepthWallpaperService { *; }
-keep class com.depthclock.wallpaper.service.DepthWallpaperService$* { *; }
