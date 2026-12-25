# Keep ManaKit model classes and QuickJS bridge intact under R8/ProGuard
-keep class io.github.manakit.model.** { *; }
-keepclassmembers class io.github.manakit.model.** { *; }
