import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.4.21"
    id("org.jetbrains.intellij.platform") version "2.20.1"
    // Maintained Grammar-Kit integration (the old org.jetbrains.grammarkit plugin is archived)
    id("org.jetbrains.intellij.platform.grammarkit") version "2.20.1"
    jacoco
}

group = "boo.fox"
version = "1.5.15a"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        create(IntelliJPlatformType.IntellijIdea, "2026.3")
        bundledPlugin("com.intellij.java")
        // SM test runner APIs (com.intellij.execution.testframework.sm.*) live in the
        // platform-testRunner bundled plugin; platform plugin 2.20.1 no longer pulls
        // them in transitively, so declare the modules explicitly.
        bundledModules("intellij.platform.smRunner", "intellij.platform.testRunner")
        // StructureViewWrapperImpl.STRUCTURE_CHANGED (used to refresh the
        // Structure tool window when HLS starts) lives in this module.
        bundledModules("intellij.platform.structureView", "intellij.platform.editor.ui")
        plugin("com.redhat.devtools.lsp4ij:0.21.0")
        pluginVerifier()
        zipSigner()
        testFrameworks(TestFrameworkType.Platform, TestFrameworkType.JUnit5, TestFrameworkType.JUnit5CodeInsight)
    }
    testImplementation(kotlin("test-junit5"))
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("org.jacoco:org.jacoco.core:0.8.16")
}

kotlin {
    jvmToolchain(25)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

tasks {
    register<org.jetbrains.intellij.platform.gradle.tasks.GenerateLexerTask>("generateHaskellLexer") {
        sourceFile.set(file("src/main/kotlin/boo/fox/haskelllsp/language/Haskell.flex"))
        // targetOutputDir is deprecated: with targetRootOutputDir + packageName the
        // generated file lands in the matching package subdirectory under the root.
        targetRootOutputDir.set(file("src/main/gen"))
        packageName.set("boo.fox.haskelllsp.language")
        // Both generators share the src/main/gen root; the new default purge would
        // delete the sibling generator's output as "stale".
        purgeOldFiles.set(false)
    }
    register<org.jetbrains.intellij.platform.gradle.tasks.GenerateParserTask>("generateHaskellParser") {
        dependsOn("generateHaskellLexer")
        sourceFile.set(file("src/main/kotlin/boo/fox/haskelllsp/language/haskell.bnf"))
        targetRootOutputDir.set(file("src/main/gen"))
        purgeOldFiles.set(false)
        // pathToParser/pathToPsiRoot are deprecated in the platform grammarkit
        // subplugin: output locations are derived from the BNF declarations.
    }

    val javaToolchains = project.extensions.getByType<JavaToolchainService>()

    jacocoTestReport {
        reports {
            xml.required = true
            html.required = true
        }
    }
    test {
        useJUnitPlatform()
        finalizedBy(jacocoTestReport)
        javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
    }

    withType<org.jetbrains.intellij.platform.gradle.tasks.RunIdeTask> {
        javaLauncher.set(javaToolchains.launcherFor(java.toolchain))
        jvmArgs("-Djdk.xml.totalEntitySizeLimit=50000000")
    }

    // Set the JVM compatibility versions
    withType<JavaCompile> {
        sourceCompatibility = "17"
        targetCompatibility = "17"
        dependsOn("generateHaskellParser")
    }

    withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
        dependsOn("generateHaskellParser")
    }

    patchPluginXml {
        sinceBuild.set("251")
        untilBuild.set(provider { null })
    }

    signPlugin {
        certificateChain.set(System.getenv("CERTIFICATE_CHAIN"))
        privateKey.set(System.getenv("PRIVATE_KEY"))
        password.set(System.getenv("PRIVATE_KEY_PASSWORD"))
    }

    publishPlugin {
        token.set(System.getenv("PUBLISH_TOKEN"))
    }
}

intellijPlatform {
    buildSearchableOptions = false
    pluginVerification {
        ides {
            create(IntelliJPlatformType.IntellijIdea, "2026.3")
            create(IntelliJPlatformType.CLion, "2026.3")
        }
    }
}

sourceSets["main"].java.srcDirs("src/main/gen")
sourceSets["main"].kotlin.srcDirs("src/main/gen")

sourceSets {
    test {
        java.srcDir("src/test/kotlin")
        kotlin.srcDir("src/test/kotlin")
    }
}
