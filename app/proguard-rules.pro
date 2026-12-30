# JSch finds its algorithms by class name, from its settings
-keep class com.jcraft.jsch.** { *; }
# Parts of JSch that are optional and not on Android
-dontwarn com.sun.jna.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.bouncycastle.**
-dontwarn org.ietf.jgss.**
-dontwarn org.newsclub.net.unix.**
-dontwarn org.slf4j.**
