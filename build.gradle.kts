import org.gradle.api.tasks.testing.logging.TestExceptionFormat

buildscript {
  dependencies {
    components {
      // JReleaser still uses the signing API removed in JGit 7.
      listOf("com.diffplug.spotless:spotless-plugin-gradle", "com.diffplug.spotless:spotless-lib-extra")
        .forEach { module ->
          withModule(module) {
            allVariants {
              withDependencies {
                removeAll { dependency -> dependency.group == "org.eclipse.jgit" }
              }
            }
          }
        }
    }
  }
}

plugins {
  `java-library`
  alias(libs.plugins.formal.tlaplus)
  alias(libs.plugins.pitest)
  alias(libs.plugins.spotless)
  alias(libs.plugins.waena.root)
  alias(libs.plugins.waena.published)
}

repositories {
  mavenCentral()
}

tlaplus {
  repository()
  tlapsRepository()
  tlapsEnabled.set(true)
  tlapsIncludes.set(listOf("**/*Proofs.tla"))
  exportStates.set(true)
  bindingPackage.set("com.github.rahulsom.jansitable")
}

configurations.named("tlapsTool") {
  // Treat rolling TLAPS pre-releases like snapshots so Gradle checks upstream on every online build.
  withDependencies {
    filterIsInstance<ExternalModuleDependency>()
      .filter { it.group == "org.tlaplus" && it.name == "tlapm" }
      .filter { it.version?.let { version -> version.endsWith("-pre") || version.endsWith("-SNAPSHOT") } == true }
      .forEach { it.isChanging = true }
  }
  resolutionStrategy.cacheChangingModulesFor(0, "seconds")
}

contacts {
  validateEmails = true
  with(addPerson("rahulsom@noreply.github.com")) {
    moniker("Rahul Somasunderam")
    roles("owner")
    github("https://github.com/rahulsom")
  }
}

group = "com.github.rahulsom"
description = "Build tables using jansi"

dependencies {
  implementation(libs.jansi)

  testImplementation(libs.junit.jupiter.api)
  testRuntimeOnly(libs.junit.jupiter.engine)
  testRuntimeOnly(libs.junit.platform.launcher)
}

pitest {
  // PIT runs tests in a separate process without the TLC export directory configured by Gradle.
  excludedTestClasses.set(setOf("com.github.rahulsom.jansitable.TableRenderingConformanceTest"))
  pitestVersion.set(libs.versions.pitest)
  junit5PluginVersion.set(libs.versions.pitestJunit5)
  timestampedReports.set(false)
}

spotless {
  java {
    palantirJavaFormat()
    targetExclude("build/generated/**")
  }
  kotlinGradle {
    ktlint()
  }
  json {
    target("*.json")
    gson().indentWithSpaces(2)
    endWithNewline()
  }
  format("config") {
    target(
      ".editorconfig",
      ".gitignore",
      ".github/**/*.yml",
      ".github/**/*.yaml",
      "gradle/**/*.toml",
      "gradle/**/*.properties",
    )
    trimTrailingWhitespace()
    endWithNewline()
  }
  format("docs") {
    target("*.adoc", "*.md")
    endWithNewline()
  }
  format("tlaplus") {
    target("src/main/tlaplus/**/*.tla", "src/main/tlaplus/**/*.cfg")
    trimTrailingWhitespace()
    endWithNewline()
  }
}

tasks.withType<Test> {
  testLogging {
    exceptionFormat = TestExceptionFormat.FULL
  }
  useJUnitPlatform()
}
