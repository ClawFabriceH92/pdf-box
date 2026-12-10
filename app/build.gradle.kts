import java.io.File
import java.util.Base64
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/**
 * La version est pilotée par la propriété Gradle `pdfboxVersionName`
 * (la CI la dérive du tag git : `-PpdfboxVersionName=1.2.3`). Sans tag, c'est
 * la valeur par défaut ci-dessous : la mise à jour intégrée compare cette
 * version à celle publiée, il faut donc l'augmenter à chaque livraison.
 * Le versionCode en découle mécaniquement : 1.2.3 -> 10203, donc strictement
 * croissant tant que les versions le sont.
 */
val appVersionName: String =
    (providers.gradleProperty("pdfboxVersionName").orNull)
        ?.trim()?.removePrefix("v")?.takeIf { it.isNotBlank() }
        ?: "1.1.1"

fun versionCodeOf(name: String): Int {
    val parts = name.split("-", "+")[0].split(".").map { it.toIntOrNull() ?: 0 }
    val major = parts.getOrElse(0) { 0 }
    val minor = parts.getOrElse(1) { 0 }
    val patch = parts.getOrElse(2) { 0 }
    require(minor in 0..99 && patch in 0..99) {
        "Version $name : minor et patch doivent rester < 100, sinon le versionCode " +
            "cesse d'être strictement croissant."
    }
    return major * 10_000 + minor * 100 + patch
}

/**
 * Signature. La clé privée ne doit **jamais** être dans le dépôt : le fichier
 * versionné `keystore/pdfbox-public.jks` permettait à n'importe qui de produire
 * un APK `com.fabrice.pdfbox` portant la même signature, et Android accepte une
 * mise à jour dès que paquet et certificat coïncident.
 *
 * La CI fournit la clé par `PDFBOX_KEYSTORE_B64` (ou `PDFBOX_KEYSTORE`, un
 * chemin) et les trois secrets associés. Sans eux, le build release est
 * **non signé** : c'est volontaire, un APK signé avec une clé publique ne
 * protège rien et donne une fausse impression de chaîne de livraison.
 */
val ciKeystoreB64: String? = providers.environmentVariable("PDFBOX_KEYSTORE_B64")
    .orNull?.takeIf { it.isNotBlank() }
val ciKeystorePath: String? = providers.environmentVariable("PDFBOX_KEYSTORE")
    .orNull?.takeIf { it.isNotBlank() }
val ciStorePassword: String? = providers.environmentVariable("PDFBOX_KEYSTORE_PASSWORD")
    .orNull?.takeIf { it.isNotBlank() }
val ciKeyAlias: String? = providers.environmentVariable("PDFBOX_KEY_ALIAS")
    .orNull?.takeIf { it.isNotBlank() }
val ciKeyPassword: String? = providers.environmentVariable("PDFBOX_KEY_PASSWORD")
    .orNull?.takeIf { it.isNotBlank() }

val hasReleaseSigning: Boolean = (ciKeystoreB64 != null || ciKeystorePath != null) &&
    ciStorePassword != null && ciKeyAlias != null && ciKeyPassword != null

android {
    namespace = "com.fabrice.pdfbox"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.fabrice.pdfbox"
        minSdk = 26
        targetSdk = 35
        versionCode = versionCodeOf(appVersionName)
        versionName = appVersionName
        resourceConfigurations += setOf("fr", "en")

        // ML Kit embarque des bibliothèques natives : sans filtre, l'APK
        // transporte quatre ABI dont deux ne servent plus (armeabi-v7a reste
        // pour les appareils 32 bits d'Android 8, x86_64 pour l'émulateur).
        ndk {
            abiFilters += setOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                val tmp = System.getenv("RUNNER_TEMP") ?: System.getProperty("java.io.tmpdir") ?: "/tmp"
                val ks = if (ciKeystoreB64 != null) {
                    File(tmp, "pdfbox-release.jks").also { file ->
                        val bytes = Base64.getDecoder().decode(ciKeystoreB64)
                        if (!file.exists() || file.length() != bytes.size.toLong()) {
                            file.writeBytes(bytes)
                        }
                    }
                } else {
                    File(ciKeystorePath!!)
                }
                storeFile = ks
                storePassword = ciStorePassword
                keyAlias = ciKeyAlias
                keyPassword = ciKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Pas de suffixe d'applicationId : les raccourcis statiques
            // (res/xml/shortcuts.xml) ciblent un paquet en dur, que les
            // ressources ne savent pas paramétrer.
            versionNameSuffix = "-debug"
        }
        release {
            // R8 est désactivé en v1 : PDFBox-Android charge ses ressources et
            // ses filtres de flux par réflexion, et un `keep` incomplet ne se
            // voit qu'à l'exécution, sur un PDF particulier. Le gain de taille
            // ne vaut pas ce risque tant que la couverture de test est manuelle.
            isMinifyEnabled = false
            isShrinkResources = false
            // Non signé si les secrets de CI sont absents (voir plus haut).
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else null
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/license.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/notice.txt",
                "META-INF/INDEX.LIST",
                "META-INF/*.kotlin_module"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
        checkDependencies = false
        htmlReport = true
        // Sans cela, la console n'affiche que la *première* erreur : corriger
        // un rapport de dix défauts demanderait dix builds.
        textReport = true
        // La bibliothèque ML Kit publie des versions plus récentes que celles
        // épinglées ici ; la mise à jour est le travail de Dependabot, pas une
        // raison de faire échouer le build.
        disable += setOf("GradleDependency", "ObsoleteLintCustomCheck")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

/** Utilisé par la CI pour nommer l'APK sans dupliquer la logique de version. */
tasks.register("printVersionName") {
    val version = appVersionName
    doLast { println(version) }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.exifinterface)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.pdfbox.android)
    implementation(libs.mlkit.text.recognition)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
