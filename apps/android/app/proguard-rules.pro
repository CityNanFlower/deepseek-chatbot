# R8 规则（release）
# 目标：只保留运行期反射/序列化真正需要的符号，其余交给 R8 收缩。

# ---------- kotlinx.serialization ----------
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# 本项目的 @Serializable 类与生成的 serializer
-keep,includedescriptorclasses class io.github.citynanflower.deepseekchat.**$$serializer { *; }
-keepclassmembers class io.github.citynanflower.deepseekchat.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.citynanflower.deepseekchat.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ---------- OkHttp / Okio ----------
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ---------- JLaTeXMath（公式渲染，含反射/资源） ----------
-keep class ru.noties.jlatexmath.** { *; }
-dontwarn ru.noties.jlatexmath.**

# ---------- 通用 ----------
# 保留行号，崩溃栈可读；不保留源文件名
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
