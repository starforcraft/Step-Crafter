import org.gradle.testing.jacoco.plugins.JacocoTaskExtension

plugins {
    id("com.refinedmods.refinedarchitect.common")
}

repositories {
    maven {
        name = "Refined Storage"
        url = uri("https://maven.creeperhost.net")
        content {
            includeGroup("com.refinedmods.refinedstorage")
        }
    }
    maven {
        name = "JEI"
        url = uri("https://maven.blamejared.com/")
    }
    maven {
        name = "EMI"
        url = uri("https://maven.terraformersmc.com/")
    }
}

val modVersion = providers.gradleProperty("modVersion").get()

refinedarchitect {
    version = modVersion
    common()
    testing()
    publishing {
        maven = true
    }
}

base {
    archivesName.set("stepcrafter-common")
}

val refinedstorageVersion = providers.gradleProperty("refinedstorageVersion").get()
val refinedstorageQuartzArsenalVersion = providers.gradleProperty("refinedstorageQuartzArsenalVersion").get()
val jeiVersion = providers.gradleProperty("jeiVersion").get()
val emiVersion = providers.gradleProperty("emiVersion").get()
val minecraftVersion = providers.gradleProperty("minecraftVersion").get()

dependencies {
    api("com.refinedmods.refinedstorage:refinedstorage-common:${refinedstorageVersion}")
    api("com.refinedmods.refinedstorage:refinedstorage-quartz-arsenal-common:${refinedstorageQuartzArsenalVersion}")

    api("mezz.jei:jei-${minecraftVersion}-common-api:${jeiVersion}")
    api("mezz.jei:jei-${minecraftVersion}-common:${jeiVersion}")
//    compileOnlyApi("dev.emi:emi-xplat-mojmap:${emiVersion}")
    compileOnly("io.github.llamalad7:mixinextras-common:0.4.1")

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
}

tasks.withType<Test>().configureEach {
    extensions.configure<JacocoTaskExtension> {
        includes = listOf("com.ultramega.stepcrafter.*")
    }
}
