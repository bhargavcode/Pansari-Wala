# Readable crash stack traces (Crashlytics / Play console with mapping.txt).
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# WebView JS bridges (reCAPTCHA OTP verifier) are called by name from JavaScript.
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# FCM data-only pushes are handled in JanshoMessagingService via Koin. Keep the service,
# handler, and Firebase Messaging entry points in minified App Distribution builds.
-keep class org.bhargav.jansho.notification.JanshoMessagingService { *; }
-keep class org.bhargav.jansho.notification.PushMessageHandler { *; }
-keep class org.bhargav.jansho.notification.PushRegistrar { *; }
-keep class com.google.firebase.messaging.** { *; }
-dontwarn com.google.firebase.messaging.**
-keep class org.koin.** { *; }

# Razorpay checkout (vendor-recommended rules).
-keep class com.razorpay.** { *; }
-dontwarn com.razorpay.**
-optimizations !method/inlining/*
-keepclasseswithmembers class * {
    public void onPayment*(...);
}
