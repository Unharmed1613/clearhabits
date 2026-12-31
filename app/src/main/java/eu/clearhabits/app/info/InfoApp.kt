package eu.clearhabits.app.info

import eu.clearhabits.app.R

/** What the shared info page (InfoScreen.kt) shows about this app. */
val ThisApp = InfoApp(
    name = "clearhabits",
    icon = R.drawable.ic_launcher_foreground,
    websiteLanguages = setOf(
        "en", "ar", "de", "es", "fr", "hi", "id", "it", "nl", "pl", "pt-br", "ru", "sl", "tr", "uk", "zh-hans", "zh-hant",
    ),
    // From `gradlew :app:dependencies --configuration releaseRuntimeClasspath`.
    libraries = listOf(
        InfoLibrary("Material Symbols", Apache2),
        InfoLibrary("Jetpack Compose, Material 3", Apache2),
        InfoLibrary(
            "AndroidX Activity, Annotation, Arch Core, Autofill, Collection, Concurrent, Core, CustomView, DataStore, " +
                "Emoji2, Fragment, Graphics, Interpolator, Lifecycle, Loader, Navigation, NavigationEvent, " +
                "ProfileInstaller, Room, SavedState, SQLite, Startup, Tracing, VersionedParcelable, ViewPager, Window",
            Apache2,
        ),
        InfoLibrary("Kotlin Standard Library", Apache2),
        InfoLibrary("kotlinx.atomicfu, kotlinx.coroutines, kotlinx.serialization", Apache2),
        InfoLibrary("JetBrains Annotations", Apache2),
        InfoLibrary("Guava ListenableFuture", Apache2),
        InfoLibrary("JSpecify", Apache2),
        InfoLibrary("Okio", Apache2),
        InfoLibrary("Reorderable (Calvin Liang)", Apache2),
        // Google's terms, not an open licence; there is no text to ship.
        InfoLibrary("Google Play services (sign-in to Google Drive)", InfoLicense("Android Software Development Kit License", null)),
        InfoLibrary("Protocol Buffers (AndroidX DataStore)", Protobuf),
    ),
)
