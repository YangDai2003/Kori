# Compose Multiplatform automatically applies its own default rules
# (default-compose-desktop-rules.pro). This file adds the rules that Kori
# needs in addition to those defaults when building the release distributable.

# JobSupport calls Job default methods with invokespecial. ProGuard may drop
# the direct Job superinterface while keeping only ChildJob/ParentJob, which
# makes the JVM verifier reject calls to an indirect superinterface method.
-keep class kotlinx.coroutines.Job { *; }
-keep class kotlinx.coroutines.JobSupport { *; }

# Preserve metadata used by Kotlin reflection and serialization.
-keepattributes Signature,Exceptions,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,AnnotationDefault,SourceFile,LineNumberTable

# Compose Multiplatform resource accessors are resolved through generated collectors.
-keep class kori.shared.generated.resources.** { *; }

# Room implementations are instantiated through @ConstructedBy and generated names.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class org.yangdai.kori.data.local.AppDatabase** { *; }
-keep class org.yangdai.kori.data.local.entity.** { *; }

# Room's bundled SQLite driver loads JNI methods by their original class/method names.
-keep class androidx.sqlite.driver.bundled.** { *; }

# DataStore's generated protobuf schema looks up message fields by reflection.
-keep class androidx.datastore.preferences.PreferencesProto { *; }
-keep class androidx.datastore.preferences.PreferencesProto$** { *; }
-keep class androidx.datastore.preferences.protobuf.** { *; }

# JavaFX loads its toolkit, Prism pipelines and WebKit bridges by class name
# from JNI; keep all com.sun.** classes shipped in the JavaFX jars.
-keep class javafx.** { *; }
-keep class com.sun.** { *; }

# Ktor discovers the default HTTP engine through ServiceLoader; the provider
# classes referenced from META-INF/services must keep their original names.
-keep class io.ktor.client.HttpClientEngineContainer { *; }
-keep class io.ktor.client.engine.** { *; }

# Polymorphic serialization hierarchies used by navigation, backup and drawing.
-keep class org.yangdai.kori.presentation.navigation.Screen { *; }
-keep class org.yangdai.kori.presentation.navigation.Screen$** { *; }
-keep class org.yangdai.kori.presentation.screen.settings.BackupData** { *; }
-keep class org.yangdai.kori.presentation.screen.settings.ONoteEntity { *; }
-keep class org.yangdai.kori.presentation.screen.settings.OFolderEntity { *; }
-keep class org.yangdai.kori.presentation.screen.settings.OpenNoteBackupData { *; }
-keep class org.yangdai.kori.presentation.component.note.drawing.DrawAction** { *; }
-keep class org.yangdai.kori.presentation.component.note.drawing.DrawState$SerializableDrawState { *; }
-keep class knet.ai.ModelsResponse { *; }
-keep class knet.ai.Model { *; }

# Classes resolved from Koin's generic/reified definitions.
-keep class org.yangdai.kori.presentation.screen.**ViewModel { *; }
-keep class org.yangdai.kori.data.repository.**Impl { *; }
-keep class knet.ConnectivityObserver { *; }
-keep class knet.JvmConnectivityObserver { *; }

# Optional platform classes referenced by dependencies.
-dontwarn java.lang.management.**
-dontwarn javax.management.**
-dontwarn android.annotation.**
-dontwarn javafx.**
-dontwarn org.graalvm.compiler.**

# Optional transitive dependencies shipped by Koog/Ktor but not used by Kori.
-dontwarn com.fasterxml.**
-dontwarn io.github.**
-dontwarn io.lettuce.**
-dontwarn io.netty.**
-dontwarn io.opentelemetry.**
-dontwarn okhttp3.internal.**
-dontwarn org.apache.**
-dontwarn reactor.**
