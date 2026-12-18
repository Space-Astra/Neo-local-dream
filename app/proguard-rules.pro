# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Cropify 0.5.1 verification: javap on the published classes.jar shows CropifyState\n# declares these exact private final MutableState delegate fields. CropImageScreen\n# reads them reflectively to map the crop frame back onto source pixels; keep the\n# class and both fields from R8 renaming/removal (debug and release read the same).\n-keep class io.moyuru.cropify.CropifyState {
    private androidx.compose.runtime.MutableState frameRect$delegate;
    private androidx.compose.runtime.MutableState imageRect$delegate;
}