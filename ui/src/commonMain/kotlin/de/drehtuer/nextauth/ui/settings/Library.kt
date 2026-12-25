package de.drehtuer.nextauth.ui.settings

/**
 * Something from others that is part of the app.
 *
 * @property groups the groups of its modules in the build. They also cover the groups below them
 */
class Library(val name: String, val licence: String, vararg val groups: String)

private const val APACHE = "Apache-2.0"

/** Everything from others that the app contains, in the order of the names. */
internal val libraries: List<Library> = listOf(
    Library("AndroidX, Jetpack Compose", APACHE, "androidx"),
    Library("CameraX", "$APACHE, BSD-3-Clause", "androidx.camera"),
    Library("Checker Framework", "MIT", "org.checkerframework"),
    Library("Compose Multiplatform", APACHE, "org.jetbrains.compose", "org.jetbrains.androidx"),
    Library("Guava and other Google libraries", APACHE, "com.google"),
    Library("Jakarta Dependency Injection", APACHE, "jakarta.inject", "javax.inject"),
    Library("JSpecify", APACHE, "org.jspecify"),
    Library("Kotlin, kotlinx", APACHE, "org.jetbrains"),
    Library("kotpass", "MIT", "app.keemobile"),
    Library("Material Symbols", APACHE),
    Library("OkHttp, Okio", APACHE, "com.squareup"),
    Library("Public Suffix List", "MPL-2.0"),
    Library("ZXing", APACHE, "com.google.zxing"),
)

/** The library that a [group] of modules in the build belongs to, or null if it is missing in the list. */
fun libraryOf(group: String): Library? = libraries
    .flatMap { library -> library.groups.map { it to library } }
    .filter { (start, _) -> group == start || group.startsWith("$start.") }
    .maxByOrNull { (start, _) -> start.length }
    ?.second
