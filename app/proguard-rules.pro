# DungeonLog R8 / ProGuard Rules
# Keeps reflection targets used by Retrofit, Gson, Room, Navigation, and ViewModel under R8 full mode.

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Retrofit service interfaces
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep interface com.example.dungeonlog.data.remote.*ApiService { *; }
-keep interface com.example.dungeonlog.data.compendium.CompendiumApiService { *; }

# Gson DTOs & custom @JsonAdapter implementations
-keep class com.example.dungeonlog.data.remote.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.example.dungeonlog.data.remote.FlexibleStringListAdapter {
    public <init>();
}

# Room entities & generated database implementation
-keep class com.example.dungeonlog.data.entity.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Fragments & AndroidViewModels instantiated reflectively by Navigation / ViewModelProvider
-keep public class com.example.dungeonlog.ui.** extends androidx.fragment.app.Fragment {
    public <init>();
}
-keep public class com.example.dungeonlog.viewmodel.** extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Keep enum values()/valueOf() used in SharedPreferences serialization (RollMode, CompendiumCategory)
-keepclassmembers enum com.example.dungeonlog.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
