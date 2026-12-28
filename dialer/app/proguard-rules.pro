# Keep the app's own code whole and readable (crash reports stay readable);
# R8 still strips unused library code such as the unused Material icons.
-keep class com.bebo.dialer.** { *; }
-dontwarn com.google.zxing.**
