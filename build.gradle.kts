import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.3.20"
    id("org.jetbrains.intellij.platform") version "2.18.1"
    id("org.jetbrains.grammarkit") version "2022.3.2.2"
    jacoco
}

group = "boo.fox"
version = "1.5.2a"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        create(IntelliJPlatformType.IntellijIdeaCommunity, "2025.1")
        bundledPlugin("com.intellij.java")
        plugin("com.redhat.devtools.lsp4ij:0.13.0")
        pluginVerifier()
        zipSigner()
        testFramework(TestFrameworkType.Platform)
    }
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jacoco:org.jacoco.core:0.8.12")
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
    register<org.jetbrains.grammarkit.tasks.GenerateLexerTask>("generateHaskellLexer") {
        sourceFile.set(file("src/main/kotlin/boo/fox/haskelllsp/language/Haskell.flex"))
        targetOutputDir.set(file("src/main/gen/boo/fox/haskelllsp/language"))
    }
    register<org.jetbrains.grammarkit.tasks.GenerateParserTask>("generateHaskellParser") {
        dependsOn("generateHaskellLexer")
        sourceFile.set(file("src/main/kotlin/boo/fox/haskelllsp/language/haskell.bnf"))
        targetRootOutputDir.set(file("src/main/gen"))
        pathToParser.set("boo/fox/haskelllsp/language/parser")
        pathToPsiRoot.set("boo/fox/haskelllsp/language/psi")
    }

    val javaToolchains = project.extensions.getByType<JavaToolchainService>()

    jacocoTestReport {
        reports {
            xml.required = true
            html.required = true
        }
    }
    test {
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

    named("setupDependencies") {
        enabled = false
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
            create(IntelliJPlatformType.IntellijIdeaCommunity, "2025.1")
            create(IntelliJPlatformType.CLion, "2025.1")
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
