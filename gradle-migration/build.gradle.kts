import java.util.Properties

// NeoKey — standard Gradle scaffold (roadmap Phase 0 item B: migration target).
// PREPARED but NOT the default build: the manual chain (build.sh / build_aab.sh +
// ci/pipeline.sh) remains canonical until the activation steps in README.md are done.
// This file wraps the SAME sources — no logic change, no file moves:
//   java/kotlin -> src/   res -> res/   assets -> assets/   manifest -> AndroidManifest.xml
//
// S1 Day 1: converted Groovy → Kotlin DSL, versions moved to the single catalog
// gradle/libs.versions.toml (proven versions only — see its header).
// S1 Day 2 (PROVEN live, not assumed): AGP 9 carries BUILT-IN Kotlin support —
// applying org.jetbrains.kotlin.android against AGP 9.5.1 REFUSES with
// «no longer required for Kotlin support since AGP 9.0» — so NO KGP alias here;
// AGP compiles the .kt sources itself, and the catalog pins the kotlin version
// for the stdlib that rides the classpath.

plugins {
    alias(libs.plugins.android.application)
}

// W133: AGP 9 resolves its runtime dependencies (kotlin-stdlib …) from the PROJECT
// repositories — pluginManagement covers only the plugin classpath.
repositories { google(); mavenCentral() }

val manifestText = rootProject.file("../AndroidManifest.xml").readText()   // W133: renamed — the old `manifest` shadowed sourceSets.main.manifest and broke AGP 9 evaluation
val vc = Regex("""versionCode="(\d+)"""").find(manifestText)!!.groupValues[1].toInt()
val vn = Regex("""versionName="([^"]+)"""").find(manifestText)!!.groupValues[1]

android {
    namespace = "com.hark.neokey"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.hark.neokey"
        minSdk = 21
        targetSdk = 36      // W130 — إلزام Play للتحديثات منذ 2026-08-31
        versionCode = vc          // single source of truth stays AndroidManifest.xml
        versionName = vn
    }

    sourceSets {
        getByName("main") {
            manifest.srcFile("../AndroidManifest.xml")
            java.srcDirs("../src")      // NOTE: AGP 8 rejects package= in the manifest — see README step 2
            kotlin.srcDirs("../src")    // S1: AGP 9 built-in Kotlin does NOT inherit java.srcDirs — the .kt tree must be named explicitly (proven: compileDebugKotlin NO-SOURCE without it)
            res.srcDirs("../res")
            assets.srcDirs("../assets")
        }
    }

    signingConfigs {
        create("release") {
            // secrets come from the vault layout only — never committed
            val envFile = rootProject.file("../.secrets/neokey.env")
            val ksFile = rootProject.file("../.secrets/neokey.keystore")
            if (envFile.exists() && ksFile.exists()) {
                val props = Properties()
                envFile.inputStream().use { props.load(it) }
                storeFile = ksFile
                storePassword = props.getProperty("NEOKEY_KS_PASS")
                keyAlias = props.getProperty("NEOKEY_KEY_ALIAS") ?: "neokey"   // W133: env-first like build.sh (drill stand-in = neokey-drill; production vault = neokey)
                keyPassword = props.getProperty("NEOKEY_KS_PASS")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false          // R8 Full Mode lands in the next roadmap step
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    lint { abortOnError = false }   // unchanged here — the abortOnError hardening is wave K1's own documented step (blueprint §11.2), not the scaffolding commit
}
