# Rules added to the app's own R8 rules in the releaseCheck build type only (see build-logic ReleaseCheck.kt), so
#  that the on-device tests can run against the minified app. Nothing here may keep a name that proguard-rules.pro
#  protects (r8-kept-names.txt lists them): the tests must still fail when one of those rules is lost.

# Libraries the test APK shares with the app. AGP leaves classes the app already contains out of the test APK, so
#  AndroidJUnitRunner, ActivityScenario, Espresso and the tests themselves call the app's minified copies of these
#  libraries, which R8 has stripped down to what the app uses (the runner fails at startup without androidx.tracing
#  and kotlin). allowobfuscation: AGP applies the app's mapping to the test APK, so renamed classes are found.
-keep,allowobfuscation class androidx.tracing.** { *; }
-keep,allowobfuscation class kotlin.** { *; }
-keep,allowobfuscation class androidx.lifecycle.** { *; }
-keep,allowobfuscation class androidx.core.** { *; }
-keep,allowobfuscation class androidx.concurrent.futures.** { *; }
-keep,allowobfuscation class com.google.common.util.concurrent.ListenableFuture { *; }
-keep,allowobfuscation class androidx.recyclerview.widget.RecyclerView { *; }
-keep,allowobfuscation class androidx.recyclerview.widget.RecyclerView$Adapter { *; }

# ReaderLaunchTest drives the reader through Compose's test rule, which creates an IdlingResourceRegistry (a coroutine
#  Job) and then reads the semantics tree, the focus and input machinery, and the Recomposer, none of which the app
#  itself calls; Compose's collections (mutableIntObjectMapOf and the like) are among them.
-keep,allowobfuscation class kotlinx.coroutines.** { *; }
-keep,allowobfuscation class androidx.compose.** { *; }
-keep,allowobfuscation class androidx.collection.** { *; }

# The compose test rule's coroutine machinery calls static bridges in the Kotlin standard library (for example
#  ContinuationInterceptor.DefaultImpls.releaseInterceptedContinuation and DebugProbesKt.probeCoroutineSuspended) by
#  their original names, which the mapping AGP applies to the test APK does not cover for them, so the coroutines
#  package keeps its names and members.
-keep class kotlin.coroutines.** { *; }

# AboutScreenTest opens the About screen the way the navigation drawer does, through About's constructor and show(),
#  which R8 may inline into the drawer's code. They keep their names too, so that the test's call does not depend on
#  the mapping AGP applies to the test APK.
-keep class com.gindin.zehutyosef.About {
  <init>();
  void show(android.content.Context);
}

# DrawerBackTest opens, closes and checks the navigation drawer by its gravity, through DrawerLayout methods the app
#  itself never calls, and asks the reader's back dispatcher whether anything still takes Back.
-keep,allowobfuscation class androidx.activity.ComponentActivity {
  androidx.activity.OnBackPressedDispatcher getOnBackPressedDispatcher();
}
-keep,allowobfuscation class androidx.activity.OnBackPressedDispatcher {
  boolean hasEnabledCallbacks();
}
-keep,allowobfuscation class androidx.drawerlayout.widget.DrawerLayout {
  void openDrawer(int);
  void closeDrawer(int);
  boolean isDrawerOpen(int);
  boolean isDrawerVisible(int);
}

# LargestTextTest hosts the reader's screen in an activity of its own and calls it, and the classes it is made of,
#  directly. R8 may rename, fold or drop what the app's own call does not need (the default-argument bridges, the
#  enums as ints), and the test APK is compiled against the source signatures, so these keep their shapes.
-keep,allowobfuscation class com.gindin.zehutyosef.reader.ContentsKt { *; }
-keep,allowobfuscation class com.gindin.zehutyosef.reader.ReaderStyle { *; }
-keep,allowobfuscation class com.gindin.zehutyosef.reader.ThemeChoice { *; }
-keep,allowobfuscation class com.gindin.zehutyosef.reader.NoteStyle { *; }
-keep,allowobfuscation class com.gindin.zehutyosef.reader.ReaderFont { *; }
-keep,allowobfuscation class com.gindin.zehutyosef.reader.BookRepository { *; }
-keep,allowobfuscation class com.gindin.zehutyosef.bookmarks.BookmarkStore { *; }
# LargestTextTest also builds the day the date header shows, from the calendar and the day model.
-keep,allowobfuscation class com.gindin.zmanlib.calendar.HebrewCalendar { *; }
-keep,allowobfuscation class com.gindin.zehutyosef.day.LiturgicalDay { *; }
-keep,allowobfuscation class com.gindin.zehutyosef.day.DaySource { *; }
-keep,allowobfuscation class com.gindin.prayerengine.model.Service { *; }
# The compose test rule's setContent calls ComponentActivity.setContent with its own arguments; R8 folds the app's
#  copy into the app's one caller, so the method keeps its shape.
-keep,allowobfuscation class androidx.activity.compose.ComponentActivityKt { *; }
# The resource ids the tests look up. With non-final ids the tests read these fields at run time, but R8 inlines the
#  ids into the app's own code and drops the R classes, which the test APK shares with the app. Each field names a
#  resource the app itself uses, so keeping them keeps nothing the release build leaves out.
-keep,allowobfuscation class com.gindin.zehutyosef.R$id {
  int text_content;
  int toolbar;
}
-keep,allowobfuscation class com.gindin.zehutyosef.R$string {
  int reader_contents_button;
  int reader_add_bookmark;
  int reader_settings_button;
}
