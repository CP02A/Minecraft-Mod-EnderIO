pluginManagement {
    plugins {
        id("net.neoforged.moddev") version "2.0.148"
        id("net.neoforged.moddev.repositories") version "2.0.148"
        // Fabric port (docs/fabric-port-plan.md). 26.x is unobfuscated: the non-remapping Loom plugin.
        // 1.19.4 (latest stable): 1.20.0-alpha.x needs Gradle 9.9.
        id("net.fabricmc.fabric-loom") version "1.19.4"
        id("net.fabricmc.fabric-loom-repositories") version "1.19.4"
    }

    repositories {
        gradlePluginPortal()
        mavenCentral()

        exclusiveContent {
            forRepository {
                maven {
                    name = "Fabric"
                    url = uri("https://maven.fabricmc.net")
                }
            }
            filter {
                includeGroupAndSubgroups("net.fabricmc")
            }
        }

        maven {
            url = uri("https://maven.parchmentmc.org")
        }

        maven {
            name = "FirstDarkDev"
            url = uri("https://maven.firstdark.dev/releases")
        }

        maven {
            name = "NeoForged"
            url = uri("https://maven.neoforged.net/releases")
            content {
                includeGroup("net.neoforged")
            }
        }
    }
}

rootProject.name = "EnderIO"

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.5.0"
    id("net.neoforged.moddev.repositories")
    // Loom's repositories (Mojang, Fabric, Loom's local caches) must be declared here: projects may not add their own.
    id("net.fabricmc.fabric-loom-repositories")
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    rulesMode = RulesMode.FAIL_ON_PROJECT_RULES

    repositories {
        maven {
            name = "Rover656 Maven"
            url = uri("https://maven.rover656.dev/releases")
            content {
                includeGroup("com.enderio")

                // Mirrors
                includeGroup("dev.gigaherz.graph")
            }
        }

        maven {
            name = "ModMaven"
            url = uri("https://modmaven.dev")
            content {
                includeGroup("mezz.jei")
                includeGroup("net.mezzdev.config")
                includeGroup("mcjty.theoneprobe")
                includeGroup("appeng")
                includeGroup("mekanism")
            }
        }

        maven {
            name = "SquidDev Maven"
            url = uri("https://maven.squiddev.cc")
            content {
                includeGroup("cc.tweaked")
            }
        }

        maven {
            name = "Jared's Maven"
            url = uri("https://maven.blamejared.com")
            content {
                includeGroup("vazkii.patchouli")
                includeGroup("net.darkhax.bookshelf")
                includeGroup("net.darkhax.enchdesc")
                includeGroup("com.almostreliable.mods")
            }
        }
  
        maven {
            name = "Curse Maven"
            url = uri("https://cursemaven.com")
            content {
                includeGroup("curse.maven")
            }
        }

        maven {
            name = "Modrinth Maven"
            url = uri("https://api.modrinth.com/maven")
            content {
                includeGroup("maven.modrinth")
            }
        }

        maven {
            name = "FTB Maven"
            url = uri("https://maven.ftb.dev/releases")
            content {
                includeGroup("dev.ftb.mods")
            }
        }

        maven {
            name = "Architectury Maven"
            url = uri("https://maven.architectury.dev/")
            content {
                includeGroup("dev.architectury")
            }
        }

        maven {
            url = uri("https://maven.creeperhost.net/release")
            content {
                includeGroup("com.refinedmods.refinedstorage")
            }
        }

        maven {
            name = "Illusive Soulworks maven"
            url = uri("https://maven.theillusivec4.top/")
            content {
                includeGroup("top.theillusivec4.curios")
            }
        }

        maven {
            name = "Fabric"
            url = uri("https://maven.fabricmc.net")
            content {
                includeGroupAndSubgroups("net.fabricmc")
                includeGroup("teamreborn")
            }
        }

        maven {
            name = "Fuzs Mod Resources (Forge Config API Port)"
            url = uri("https://raw.githubusercontent.com/Fuzss/modresources/main/maven/")
            content {
                includeGroup("fuzs.forgeconfigapiport")
            }
        }

        mavenLocal() {
            content {
                includeGroup("com.enderio")
                includeGroup("net.neoforged")
            }
        }
    }
}

include("endercore")
include("enderio")
// Fabric build of endercore: shared sources rewritten to the shim (docs/fabric-port-plan.md, phase 5).
include("endercore-fabric")
// TODO(26.3): Re-include once AE2, Mekanism, Refined Storage and LaserIO publish 26.3 builds.
// include("enderio-modded-conduits")
