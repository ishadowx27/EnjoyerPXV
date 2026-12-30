# wvbridge JNI: native platform settings and cookie internals.
-keep class top.kagg886.wvbridge.config.internal.** {
    *;
}
-keep class top.kagg886.wvbridge.internal.cookie.** {
    *;
}

-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn androidx.test.platform.app.InstrumentationRegistry

-assumevalues public class androidx.compose.runtime.ComposeRuntimeFlags {
    static boolean isLinkBufferComposerEnabled return true;
}

-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# https://issuetracker.google.com/222232895
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.Sidecar*

-keepattributes LineNumberTable
-allowaccessmodification
-repackageclasses

# Google ML Kit (text in pictures, language detection, on-phone translation).
# ML Kit finds its parts by name at run time; without these rules the shrunk release build removes them and
# reading fails with "Attempt to invoke virtual method ... getClass() on a null object reference".
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_**

# Server folders. smbj's parts find each other through annotations, JSch loads its encryption by name.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod
-keep class net.engio.mbassy.** { *; }
-keepclassmembers class com.hierynomus.** {
    @net.engio.mbassy.listener.Handler *;
}
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.hierynomus.**
-dontwarn com.jcraft.jsch.**
-dontwarn com.rapid7.**
-dontwarn net.engio.mbassy.**
-dontwarn org.apache.commons.net.**
-dontwarn org.bouncycastle.**
-dontwarn org.ietf.jgss.**
-dontwarn javax.el.**
-dontwarn javax.naming.**
-dontwarn javax.security.auth.**
-dontwarn com.sun.**
-dontwarn org.newsclub.**
-dontwarn org.apache.logging.log4j.**
