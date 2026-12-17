# ============================================================================
# R8 / ProGuard 规则（P5：开启发布混淆）
# 说明：Compose、Hilt、Room 的 consumer rules 已由各自依赖自带，这里只补
#      本项目特有的、R8 无法自动推断的部分。
# ============================================================================

# ---- 保留行号，便于线上崩溃栈可读 ----
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---- kotlinx.serialization（备份文件用）----
# @Serializable 类生成的序列化器会被反射式查找，必须保留
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.schedule.assistant.** {
    *** Companion;
}
-keepclasseswithmembers class com.schedule.assistant.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.schedule.assistant.**$$serializer { *; }

# 备份数据模型字段名参与 JSON 序列化，字段不能被混淆掉
-keep class com.schedule.assistant.data.db.entity.** { *; }
-keep class com.schedule.assistant.backup.** { *; }

# ---- Hilt 生成的组件 ----
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper

# ---- Room 生成的实现类 ----
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# ---- 提醒接收器由系统通过清单反射实例化 ----
-keep class com.schedule.assistant.receiver.** { *; }

# ---- 桌面小组件由系统通过清单反射实例化 ----
-keep class com.schedule.assistant.widget.WeeklyScheduleWidgetProvider { *; }
