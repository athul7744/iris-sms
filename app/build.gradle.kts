import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Release signing. The key's details come from a private file that git
// ignores: keystore.properties here, or the file that local.properties names
// as signing.properties. The SIGNING_* environment variables win over it.
// With neither, release APKs come out unsigned instead of failing.
fun readProperties(file: File) = Properties().apply { if (file.isFile) file.inputStream().use(::load) }

val signingDetails: Properties =
    readProperties(
        readProperties(rootProject.file("local.properties"))
            .getProperty("signing.properties")
            ?.let(::File)
            ?: rootProject.file("keystore.properties"),
    )

fun signing(
    variable: String,
    key: String,
): String? = System.getenv(variable) ?: signingDetails.getProperty(key)

val signingKeystoreFile = signing("SIGNING_KEYSTORE_FILE", "storeFile")
val signingKeystorePassword = signing("SIGNING_KEYSTORE_PASSWORD", "storePassword")
val signingKeyAlias = signing("SIGNING_KEY_ALIAS", "keyAlias")

// Without a password of its own, the key has the keystore's.
val signingKeyPassword = signing("SIGNING_KEY_PASSWORD", "keyPassword") ?: signingKeystorePassword
val hasReleaseSigning =
    !signingKeystoreFile.isNullOrBlank() &&
        !signingKeystorePassword.isNullOrBlank() &&
        !signingKeyAlias.isNullOrBlank() &&
        !signingKeyPassword.isNullOrBlank()

android {
    namespace = "app.clearsms"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.athul.iris"
        minSdk = 23
        targetSdk = 35
        versionCode = 5
        versionName = "1.4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = file(signingKeystoreFile!!)
                storePassword = signingKeystorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // Unsigned without the key's details (see the top of this file).
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // The same source gives the same APK: no git revision inside, and
            // PNGs stored as they are, since aapt2 packs them differently on
            // each system.
            vcsInfo {
                include = false
            }
            isCrunchPngs = false
            // R8 code shrinking + resource shrinking keep the APK small.
            // Obfuscation is disabled in proguard-rules.pro (-dontobfuscate):
            // the app is open source, so auditability is preserved while dead
            // code and unused resources are still removed. Room, Hilt and
            // kotlinx.serialization are covered by their bundled consumer
            // rules plus the curated app rules in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    // No Play Store dependency block: Google encrypts it, and only the store reads it.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // java.time and other modern JDK APIs are used with minSdk 23.
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        // BuildConfig.VERSION_NAME feeds the Settings → About release-notes link.
        buildConfig = true
    }

    androidResources {
        // Android 13+ per-app language picker (Settings → Apps → Iris SMS →
        // Language). AGP generates res/xml/_generated_res_locale_config.xml
        // from the values-<locale>/ folders that exist plus the default locale
        // named in res/resources.properties, and wires android:localeConfig
        // into the merged manifest - so a new values folder is all a
        // translation needs, with its name below.
        generateLocaleConfig = true
        // Libraries bring text in about 80 languages; keep the app's own.
        localeFilters += listOf("en", "b+hi+Latn", "de", "es", "hi")
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE.md"
            excludes += "/META-INF/LICENSE-notice.md"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                // Native graphics for the WHOLE suite, set once and uniformly.
                // Per-test @GraphicsMode / @Config values fork extra Robolectric
                // sandbox classloaders, which race on the JVM-global native
                // runtime extraction (FileSystemAlreadyExistsException ->
                // UnsatisfiedLinkError); RobolectricSandboxConventionTest
                // enforces that no test splits the sandbox.
                test.systemProperty("robolectric.graphicsMode", "NATIVE")
                // CI-repro mode: `./gradlew -PciRepro testDebugUnitTest` caps
                // the TEST JVM (not the daemon) at 2 visible cores, matching
                // the 2-vCPU GitHub runners. Runtime.availableProcessors()
                // then reports 2, so Dispatchers.Default, ForkJoinPool and
                // Robolectric size their pools like CI. Normal builds are
                // untouched. Kept permanently for hunting CI-only hangs.
                if (project.hasProperty("ciRepro")) {
                    test.jvmArgs("-XX:ActiveProcessorCount=2")
                }
            }
        }
    }

    sourceSets {
        getByName("main") {
            kotlin.srcDir("src/main/kotlin")
            // The release notes, for What's new: `changelogs/<versionCode>.txt`.
            assets.srcDir("$rootDir/fastlane/metadata/android/en-US")
            // Bundled parser tables as CLASSPATH resources, so the pure-JVM
            // domain parsers (and their plain JUnit tests) load them with no
            // Android Context. `assets/tables/` mirrors `rules/tables/`
            // (identity enforced by a unit test); `rules/brands/` is the
            // master of brands.json, packaged directly.
            resources.srcDir("src/main/assets/tables")
            // Named guard patterns, same arrangement: `assets/guards/`
            // mirrors `rules/guards.json` (identity enforced by a unit test).
            resources.srcDir("src/main/assets/guards")
            resources.srcDir("$rootDir/rules/brands")
        }
        getByName("debug") {
            // Robolectric unit tests read the DEBUG merged assets; exposing the
            // committed Room schema JSONs here lets MigrationTestHelper load
            // them. Debug-only: release APKs never include them.
            assets.srcDir("$projectDir/schemas")
        }
        getByName("test") {
            kotlin.srcDir("src/test/kotlin")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Publish human-friendly artifact names: IrisSMS.apk for release builds
// (what ends up attached to a GitHub release) and IrisSMS-debug.apk for debug builds,
// instead of Gradle's default app-<buildType>.apk.
androidComponents {
    onVariants { variant ->
        val suffix = if (variant.buildType == "release") "" else "-${variant.buildType}"
        variant.outputs.forEach { output ->
            (output as? com.android.build.api.variant.impl.VariantOutputImpl)
                ?.outputFileName
                ?.set("IrisSMS$suffix.apk")
        }
    }
}

// --- Offline guard: no HTTP client may ever ship in the release APK --------
// The app's only request is its daily check for a new release. OkHttp
// used to ride in transitively via Coil 2 and put 100+ dead network classes
// in the dex - contradicting that promise to anyone who unzips the APK and
// plausibly tripping heuristic AV engines. This task scans every classes*.dex
// in the packaged release APK for the type descriptors of known HTTP clients
// and fails the build if any appears. Dex type descriptors are stored as
// plain MUTF-8 strings, so a byte search is exact: a hit means the dex
// references (or defines) a class in that package. It gates assembleRelease
// itself (not just CI), so local builds and GitHub CI both enforce it.
abstract class CheckApkNoHttpClientTask : DefaultTask() {
    @get:InputDirectory
    abstract val apkDir: DirectoryProperty

    @get:Input
    abstract val forbiddenDescriptors: ListProperty<String>

    @TaskAction
    fun check() {
        val apks = apkDir.get().asFile.listFiles { f -> f.extension == "apk" }.orEmpty()
        check(apks.isNotEmpty()) { "No APK found in ${apkDir.get()} - nothing to verify" }
        val offenders = mutableListOf<String>()
        var dexSeen = 0
        for (apk in apks) {
            ZipFile(apk).use { zip ->
                for (entry in zip.entries().asSequence()) {
                    if (!entry.name.matches(Regex("""classes\d*\.dex"""))) continue
                    dexSeen++
                    val dex = zip.getInputStream(entry).readBytes().toString(Charsets.ISO_8859_1)
                    for (descriptor in forbiddenDescriptors.get()) {
                        if (descriptor in dex) offenders += "${apk.name}!${entry.name} contains $descriptor"
                    }
                }
            }
        }
        check(dexSeen > 0) { "APK contained no classes*.dex - verification impossible" }
        if (offenders.isNotEmpty()) {
            throw GradleException(
                "HTTP-client classes found in the release APK - the app needs none for its one daily " +
                    "request, so no HTTP client may ship:\n  " +
                    offenders.joinToString("\n  ") +
                    "\nIf a dependency dragged one in, exclude it or use a network-free variant " +
                    "(Coil 3 core, not coil-network-okhttp).",
            )
        }
        logger.lifecycle("OK: no HTTP-client classes in ${apks.joinToString { it.name }} ($dexSeen dex file(s) scanned)")
    }
}

androidComponents {
    onVariants(androidComponents.selector().withBuildType("release")) { variant ->
        tasks.register<CheckApkNoHttpClientTask>("checkReleaseApkNoHttpClient") {
            group = "verification"
            description = "Fails if the release APK dex references any known HTTP client"
            apkDir.set(variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.APK))
            forbiddenDescriptors.set(
                listOf(
                    "Lokhttp3/", // OkHttp
                    "Lio/netty/", // Netty
                    "Lorg/apache/http/", // Apache HttpClient 4.x (bundled copies)
                    "Lorg/apache/hc/", // Apache HttpClient 5.x
                    "Lcz/msebera/android/httpclient/", // repackaged Apache HttpClient
                    "Lcom/android/volley/", // Volley
                    "Lretrofit2/", // Retrofit
                    "Lio/ktor/client/", // Ktor client
                ),
            )
        }
    }
}

// The guard gates assembleRelease itself: packageRelease -> guard -> assembleRelease.
tasks.matching { it.name == "assembleRelease" }.configureEach {
    dependsOn("checkReleaseApkNoHttpClient")
}

// TranslationStatusTest reads the repo README to verify the generated
// translation table. README.md is not otherwise a test input, so without this
// an edit to it would leave the test task UP-TO-DATE and the check would not
// re-run locally (CI always starts cold). Resource files are already inputs.
tasks.withType<Test>().configureEach {
    inputs.file(rootProject.file("README.md")).withPathSensitivity(PathSensitivity.RELATIVE)
}

// Exported Room schemas (schemas/<db>/<version>.json) are committed so future
// schema changes can ship validated migrations against the released baseline.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// assets/sender_ids.db (30 MB raw) packs to about 10 MB in the APK.

dependencies {
    // Core AndroidX + lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose (versions from the BOM)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.room.paging)
    ksp(libs.room.compiler)

    // Paging (large message lists load incrementally instead of whole tables)
    implementation(libs.androidx.paging.runtime)
    implementation(libs.androidx.paging.compose)

    // Serialization + coroutines
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    // WorkManager + DataStore
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    // Device-lock gate for Settings → Privacy → Show balance. BIOMETRIC_WEAK
    // or DEVICE_CREDENTIAL: fingerprint/face AND PIN/pattern/password all
    // unlock - purely local, no new permissions.
    implementation(libs.androidx.biometric)

    // Images + permissions. Coil 3 renders contact photos (content:// URIs,
    // ui/components/SenderAvatar.kt) and MMS attachment files. Coil 3's core
    // has NO network dependency - HTTP support lives in the separate
    // coil-network-okhttp artifact, which this app deliberately does not
    // include. checkReleaseApkNoHttpClient guards this.
    implementation(libs.coil.compose)
    implementation(libs.accompanist.permissions)

    // Material Components (provides the XML Theme.Material3.* parent used in themes.xml)
    implementation(libs.google.material)

    // Desugaring (java.time on minSdk 23)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // Unit tests
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(libs.turbine)
    // Migration tests validate committed schemas; worker tests need a test WorkManager.
    testImplementation(libs.room.testing)
    testImplementation(libs.androidx.work.testing)
    // Schema-shape tests reflect over serializable models with kotlin.reflect.
    testImplementation(kotlin("reflect"))
}
