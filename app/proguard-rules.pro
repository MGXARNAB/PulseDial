# Keep Telecom services, custom views, and FileProvider when R8 minification is enabled
-keep class com.mgxarnab.pulsedial.telecom.** { *; }
-keep class com.mgxarnab.pulsedial.ui.SoftGlassSwipeDockView { *; }
-keep class com.mgxarnab.pulsedial.ui.AnswerEffectView { *; }
-keep class com.mgxarnab.pulsedial.ui.PhotoCropView { *; }
-keep class com.mgxarnab.pulsedial.ui.ExpressiveBackdropView { *; }
-keep class androidx.core.content.FileProvider { *; }
