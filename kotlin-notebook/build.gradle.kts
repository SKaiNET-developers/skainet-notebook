import org.gradle.api.attributes.Category
import org.gradle.api.attributes.DocsType
import org.gradle.api.attributes.Usage
import org.gradle.api.tasks.bundling.Jar

plugins {
    alias(libs.plugins.jetbrainsKotlinJvm)
    alias(libs.plugins.vanniktech.mavenPublish)
    alias(libs.plugins.shadow.jar)
    alias(libs.plugins.jetbrains.dokka)
    alias(libs.plugins.jupyter.api)
}

// The Kotlin Jupyter plugin adds maven.pkg.jetbrains.space to this project. That host is gone, and a repository
// declared on a project replaces the ones in settings.gradle.kts, so nothing resolved. Everything this module
// needs is on Maven Central.
fun dropDeadRepositories() = repositories.removeIf { it is MavenArtifactRepository && it.url.host == "maven.pkg.jetbrains.space" }
dropDeadRepositories()
afterEvaluate { dropDeadRepositories() }
repositories {
    mavenCentral()
    google()
}

// Configuration to resolve source JARs for dependencies (we'll include only SKaiNET libs)
val skainetSources by configurations.creating {
    isCanBeResolved = true
    isCanBeConsumed = false
    // Ask specifically for the 'sources' variants
    attributes {
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.DOCUMENTATION))
        attribute(DocsType.DOCS_TYPE_ATTRIBUTE, objects.named(DocsType.SOURCES))
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
    }
}

dependencies {
    implementation(libs.skainet.lang.core)
    implementation(libs.skainet.lang.models)
    implementation(libs.skainet.lang.dag)
    implementation(libs.skainet.compile.core)
    implementation(libs.skainet.compile.dag)
    implementation(libs.skainet.backend.cpu)
    implementation(libs.skainet.data.api)
    implementation(libs.skainet.data.simple)
    implementation(libs.skainet.data.source)
    implementation(libs.skainet.frontend.core)
    implementation(libs.skainet.frontend.text)
    implementation(libs.skainet.io.core)
    implementation(libs.skainet.io.gguf)
    implementation(libs.skainet.io.onnx)
    implementation(libs.skainet.io.safetensors)

    // The Graphviz cell renderer lives in a separate, Maven-publishable KMP
    // module so non-notebook consumers can depend on it directly. chasm + weh
    // come in transitively as runtime deps of that module; the shadowJar
    // include list below bundles them into the published uber-jar.
    implementation(project(":skainet-notebook-extensions"))

    // Resolve sources for SKaiNET libraries to package into our -sources.jar
    add("skainetSources", libs.skainet.lang.core)
    add("skainetSources", libs.skainet.lang.models)
    add("skainetSources", libs.skainet.lang.dag)
    add("skainetSources", libs.skainet.compile.core)
    add("skainetSources", libs.skainet.compile.dag)
    add("skainetSources", libs.skainet.backend.cpu)
    add("skainetSources", libs.skainet.data.api)
    add("skainetSources", libs.skainet.data.simple)
    add("skainetSources", libs.skainet.data.source)
    add("skainetSources", libs.skainet.frontend.core)
    add("skainetSources", libs.skainet.frontend.text)
    add("skainetSources", libs.skainet.io.core)
    add("skainetSources", libs.skainet.io.gguf)
    add("skainetSources", libs.skainet.io.onnx)
    add("skainetSources", libs.skainet.io.safetensors)

    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    // SKaiNET's CPU backend uses the JDK Vector API (jdk.incubator.vector) for
    // SIMD-accelerated kernels. The module is not in the default module graph,
    // so without --add-modules the runtime probe in NotebookInfoTest would
    // always see "Vector API not available" and we'd never exercise the
    // active-path branch.
    jvmArgs("--add-modules", "jdk.incubator.vector")
}

tasks.processJupyterApiResources {
    libraryProducers = listOf("sk.ainet.app.notebook.integration.SKaiNETJupyterIntegration")
}

kotlin {
    jvmToolchain(21)
}


val sourcesJar by tasks.registering(Jar::class) {
    archiveClassifier.set("sources")
    from(kotlin.sourceSets.main.get().kotlin)

    // Also package sources from SKaiNET dependencies (if they publish sources).
    // KMP sources jars root their files under source-set directories
    // (commonMain/sk/ainet/..., jvmMain/sk/ainet/...). IDEs attach this jar and
    // look sources up by package path (sk/ainet/...), so the prefix must be
    // stripped or navigation falls back to decompiled class files.
    from(providers.provider {
        configurations["skainetSources"].resolve().map { zipTree(it) }
    }) {
        eachFile {
            relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray())
        }
        includeEmptyDirs = false
    }

    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

artifacts {
    add("archives", sourcesJar)
}

tasks.shadowJar {
    archiveClassifier.set("")

    // Include all skainet dependencies including JVM variants
    dependencies {
        include(dependency("sk.ainet.core:skainet-lang-core"))
        include(dependency("sk.ainet.core:skainet-lang-models"))
        include(dependency("sk.ainet.core:skainet-lang-core-jvm"))
        include(dependency("sk.ainet.core:skainet-lang-models-jvm"))
        include(dependency("sk.ainet.core:skainet-lang-dag"))
        include(dependency("sk.ainet.core:skainet-lang-dag-jvm"))
        include(dependency("sk.ainet.core:skainet-compile-core"))
        include(dependency("sk.ainet.core:skainet-compile-core-jvm"))
        include(dependency("sk.ainet.core:skainet-compile-dag"))
        include(dependency("sk.ainet.core:skainet-compile-dag-jvm"))
        include(dependency("sk.ainet.core:skainet-backend-cpu"))
        include(dependency("sk.ainet.core:skainet-compile-core-jvm"))
        include(dependency("sk.ainet.core:skainet-backend-cpu-jvm"))
        include(dependency("sk.ainet.core:skainet-backend-api-jvm"))
        include(dependency("sk.ainet.core:skainet-lang-ksp-annotations-jvm"))
        include(dependency("sk.ainet.core:skainet-data-api-jvm"))
        include(dependency("sk.ainet.core:skainet-data-simple-jvm"))
        include(dependency("sk.ainet.core:skainet-data-source-jvm"))
        include(dependency("sk.ainet.core:skainet-frontend-core-jvm"))
        include(dependency("sk.ainet.core:skainet-frontend-text-jvm"))
        include(dependency("sk.ainet.core:skainet-io-core-jvm"))
        include(dependency("sk.ainet.core:skainet-io-gguf-jvm"))
        include(dependency("sk.ainet.core:skainet-io-onnx-jvm"))
        include(dependency("sk.ainet.core:skainet-io-safetensors-jvm"))

        // Bundle the renderer module and the wasm runtime so notebook
        // consumers resolving the published kotlin-notebook jar via
        // @file:DependsOn don't need any additional repositories. The POM is
        // rewritten to drop runtime deps, so the extensions module + chasm +
        // weh AND THEIR TRANSITIVES have to live inside the shaded artifact —
        // at runtime the kernel resolves via POM only, so any transitive that
        // isn't shaded here surfaces as a NoClassDefFoundError on first cell
        // that touches the wasm path.
        include(project(":skainet-notebook-extensions"))
        include(dependency("io.github.charlietap.chasm:.*"))
        include(dependency("at.released.weh:.*"))
        // kotlin-result — chasm uses Result for its ChasmResult/Success/Error.
        // Missing this caused `NoClassDefFoundError: com/github/michaelbull/result/BindException`
        // in cells that exercised GraphvizWasm.
        include(dependency("com.michael-bull.kotlin-result:.*"))
        // arrow-core — used internally by chasm + weh for typed errors.
        include(dependency("io.arrow-kt:.*"))
        // kotlinx-io — chasm decoder reads wasm via SourceReader.
        include(dependency("org.jetbrains.kotlinx:kotlinx-io-.*"))
        // pbandk — weh's protocol-buffer encoded message types.
        include(dependency("pro.streem.pbandk:.*"))

        // ktor — skainet-data-source's JvmDataSourceResolver constructs
        // HttpClient(CIO) in its default fetcher. Without the full ktor client
        // stack shaded in, the first `JvmDataSourceResolver()` in a notebook
        // throws `NoClassDefFoundError: io/ktor/client/engine/cio/CIO`.
        include(dependency("io.ktor:.*"))
        // slf4j-api — referenced by ktor-client-logging and
        // kotlinx-coroutines-slf4j. API only, deliberately no binding: a
        // library jar must not impose a logging implementation.
        include(dependency("org.slf4j:slf4j-api"))
        include(dependency("org.jetbrains.kotlinx:kotlinx-coroutines-slf4j"))
        // kotlinx-serialization — JSON parsing used by the io modules
        // (safetensors headers) and ktor content negotiation.
        include(dependency("org.jetbrains.kotlinx:kotlinx-serialization-.*"))
    }

    // Several bundled libraries register implementations via
    // META-INF/services (ktor engines, coroutines dispatchers). Without
    // merging, the first service file wins and the rest are silently dropped.
    mergeServiceFiles()
}

// Publish the shadow uber-jar as the main artifact and drop all runtime deps
// from the POM. Kotlin Jupyter's `@file:DependsOn` resolves transitively from
// the published POM, so a single self-contained jar with an empty
// <dependencies> block is the most reliable distribution shape for notebook
// consumers and sidesteps any future POM-coordinate breakage in upstream
// SKaiNET modules.
tasks.named<Jar>("jar") {
    enabled = false
}

// Gradle module metadata (`.module`) takes precedence over the POM for any
// resolver that knows how to read it — including the Kotlin Jupyter kernel.
// The default `.module` for this project lists apiElements/runtimeElements
// variants whose `files[]` are empty (because `jar` is disabled above), and
// the actual shadow jar lives only in a `shadowRuntimeElements` variant that
// Kotlin Jupyter doesn't select. The consumer ends up downloading our
// transitive deps without our main artifact — so imports like
// `sk.ainet.app.notebook.display.*` fail to resolve in cell compilation.
//
// Disabling module metadata generation forces resolvers back to the POM,
// which correctly points at the shadow jar (empty dependencies + a single
// .jar artifact = exactly what we want for notebook consumers).
tasks.withType<GenerateModuleMetadata>().configureEach {
    enabled = false
}

afterEvaluate {
    publishing.publications.withType<MavenPublication>().configureEach {
        artifacts.toList()
            .filter { it.classifier.isNullOrEmpty() && it.extension == "jar" }
            .forEach { artifacts.remove(it) }
        artifact(tasks.shadowJar) { classifier = "" }

        pom.withXml {
            val root = asNode()
            (root.get("dependencies") as? groovy.util.NodeList)
                ?.toList()
                ?.forEach { root.remove(it as groovy.util.Node) }
        }
    }
}
