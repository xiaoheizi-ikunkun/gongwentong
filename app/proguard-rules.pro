# 保留 JSoup / OkHttp 反射用到的类
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
