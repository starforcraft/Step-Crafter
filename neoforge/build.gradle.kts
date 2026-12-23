import net.neoforged.moddevgradle.dsl.NeoForgeExtension as NeoForge

plugins {
    id("com.refinedmods.refinedarchitect.neoforge")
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
    modId = "stepcrafter"
    version = modVersion
    neoForge()
    dataGeneration(project(":common"))

//    project.afterEvaluate {
//        project.extensions.getByType<NeoForge>().runs.named("data") {
//            programArguments.addAll(
//                "--existing-mod", "refinedstorage"
//            )
//        }
//    }

    publishing {
        maven = true
    }
}

base {
    archivesName.set("stepcrafter-neoforge")
}

val refinedstorageVersion = providers.gradleProperty("refinedstorageVersion").get()
val refinedstorageQuartzArsenalVersion = providers.gradleProperty("refinedstorageQuartzArsenalVersion").get()
val jeiVersion = providers.gradleProperty("jeiVersion").get()
val emiVersion = providers.gradleProperty("emiVersion").get()
val minecraftVersion = providers.gradleProperty("minecraftVersion").get()

val commonJava = configurations.named("commonJava")
val commonResources = configurations.named("commonResources")

dependencies {
    compileOnly(project(":common"))
    commonJava(project(path = ":common", configuration = "commonJava"))
    commonResources(project(path = ":common", configuration = "commonResources"))
    api("com.refinedmods.refinedstorage:refinedstorage-neoforge:${refinedstorageVersion}")
    api("com.refinedmods.refinedstorage:refinedstorage-quartz-arsenal-neoforge:${refinedstorageQuartzArsenalVersion}")

    runtimeOnly("mezz.jei:jei-${minecraftVersion}-neoforge:${jeiVersion}")
    compileOnlyApi("mezz.jei:jei-${minecraftVersion}-common-api:${jeiVersion}")
    compileOnlyApi("mezz.jei:jei-${minecraftVersion}-neoforge-api:${jeiVersion}")
//    runtimeOnly("dev.emi:emi-neoforge:${emiVersion}")
//    compileOnlyApi("dev.emi:emi-neoforge:${emiVersion}")
}
