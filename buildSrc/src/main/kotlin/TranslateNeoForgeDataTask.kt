import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Translates the NeoForge-only keys in data files (generated on NeoForge, shared by both loaders) to their Fabric API
 * equivalents for the Fabric jar, see [NeoForgeDataTranslator]. Files without NeoForge keys are copied unchanged;
 * [excludes] (e.g. `data/neoforge/`) are left out. Fails on a NeoForge key it cannot translate, so new datagen output
 * cannot silently break the Fabric build.
 *
 * This stands in for the datagen side of plan phase 3d (datagen writing `fabric:load_conditions` itself); once
 * datagen does, the task only checks that nothing is left to translate.
 */
abstract class TranslateNeoForgeDataTask : DefaultTask() {
    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sourceDirs: ConfigurableFileCollection

    /** Path prefixes (relative, with `/`) to leave out, e.g. `data/neoforge/`. */
    @get:Input
    abstract val excludes: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    init {
        group = "build"
        description = "Translates NeoForge-only keys in data files to Fabric API keys."
        excludes.convention(emptyList())
    }

    @TaskAction
    fun translate() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()
        val translated = mutableListOf<String>()
        val problems = mutableListOf<String>()

        for (root in sourceDirs.files.filter { it.isDirectory }) {
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                val relative = file.relativeTo(root).invariantSeparatorsPath
                if (excludes.get().any { relative.startsWith(it) }) return@forEach
                val target = File(out, relative)
                target.parentFile.mkdirs()
                // Data (load conditions) and client assets (NeoForge model loaders, NeoForgeAssetTranslator).
                val isData = relative.startsWith("data/")
                val isAsset = relative.startsWith("assets/")
                if (!(isData || isAsset) || !relative.endsWith(".json") || !file.readText().contains("neoforge:")) {
                    file.copyTo(target, overwrite = true)
                    return@forEach
                }

                try {
                    val json = JsonSlurper().parseText(file.readText())
                    val result = if (isData) NeoForgeDataTranslator.translate(json) else NeoForgeAssetTranslator.translate(json)
                    target.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(result)))
                    translated += relative
                } catch (e: IllegalArgumentException) {
                    problems += "$relative: ${e.message}"
                }
            }
        }

        val report = reportFile.get().asFile
        report.parentFile.mkdirs()
        report.writeText("translated files: ${translated.size}\n" + translated.joinToString("\n") { "  $it" } + "\n")
        if (problems.isNotEmpty()) {
            throw GradleException("NeoForge data the Fabric build cannot translate:\n" + problems.joinToString("\n") { "  $it" })
        }
        logger.lifecycle("Translated NeoForge keys in ${translated.size} data files")
    }
}

/**
 * The translation rules (pure functions over parsed JSON, unit tested):
 * - `"neoforge:conditions": [c...]` becomes `"fabric:load_conditions"` (one condition, `fabric:and` for several) with
 *   `neoforge:not` -> `fabric:not`, `neoforge:and`/`or` -> `fabric:and`/`or`, `neoforge:mod_loaded` ->
 *   `fabric:all_mods_loaded`, `neoforge:tag_empty` -> `fabric:not` of `fabric:tags_populated` (registry defaults to
 *   `minecraft:item`, as on NeoForge).
 * - `"neoforge:ingredient_type"` (custom ingredients) is kept: endercore-fabric reads the registered Ender IO types
 *   in NeoForge's format (`IngredientCodecMixin`).
 * - Any other `neoforge:` key or value is an error.
 */
object NeoForgeDataTranslator {
    fun translate(json: Any?): Any? = when (json) {
        is Map<*, *> -> translateObject(json)
        is List<*> -> json.map { translate(it) }
        is String -> if (json.startsWith("neoforge:")) throw IllegalArgumentException("untranslated value $json") else json
        else -> json
    }

    private fun translateObject(json: Map<*, *>): Map<String, Any?> {
        val result = LinkedHashMap<String, Any?>()
        for ((rawKey, value) in json) {
            val key = rawKey.toString()
            when {
                key == "neoforge:conditions" -> {
                    val conditions = (value as? List<*>)?.map { condition(it) }
                        ?: throw IllegalArgumentException("neoforge:conditions is not a list")
                    result["fabric:load_conditions"] = if (conditions.size == 1) conditions[0]
                    else mapOf("condition" to "fabric:and", "values" to conditions)
                }
                // Read in NeoForge's format by endercore-fabric (IngredientCodecMixin) for Ender IO's own types.
                key == "neoforge:ingredient_type" -> result[key] = value
                key.startsWith("neoforge:") -> throw IllegalArgumentException("untranslated key $key")
                else -> result[key] = translate(value)
            }
        }
        return result
    }

    fun condition(json: Any?): Map<String, Any?> {
        val map = json as? Map<*, *> ?: throw IllegalArgumentException("condition is not an object: $json")
        return when (val type = map["type"]) {
            "neoforge:not" -> mapOf("condition" to "fabric:not", "value" to condition(map["value"]))
            "neoforge:and" -> mapOf("condition" to "fabric:and", "values" to (map["values"] as List<*>).map { condition(it) })
            "neoforge:or" -> mapOf("condition" to "fabric:or", "values" to (map["values"] as List<*>).map { condition(it) })
            "neoforge:mod_loaded" -> mapOf("condition" to "fabric:all_mods_loaded", "values" to listOf(map["modid"]))
            "neoforge:tag_empty" -> mapOf("condition" to "fabric:not", "value" to mapOf(
                "condition" to "fabric:tags_populated",
                "registry" to (map["registry"] ?: "minecraft:item"),
                "values" to listOf(map["tag"]),
            ))
            else -> throw IllegalArgumentException("unknown condition type $type")
        }
    }
}

/**
 * The client asset rules: NeoForge's model loaders that endercore-fabric implements under its own ids (isolation
 * rule 3), see `com.enderio.core.platform.fabric.client.model`:
 * - block models: `"loader": "neoforge:composite"` becomes `"fabric:type": "endercore:composite"` (Fabric API's
 *   model type key);
 * - item models: `"type": "neoforge:fluid_container"` becomes `"endercore:fluid_container"`;
 * - NeoForge's bucket fluid mask texture `neoforge:item/mask/bucket_fluid` becomes endercore-fabric's copy.
 * Any other `neoforge:` key or value is an error.
 */
object NeoForgeAssetTranslator {
    private val VALUES = mapOf(
        "neoforge:fluid_container" to "endercore:fluid_container",
        "neoforge:item/mask/bucket_fluid" to "endercore:item/mask/bucket_fluid",
    )

    fun translate(json: Any?): Any? = when (json) {
        is Map<*, *> -> {
            val result = LinkedHashMap<String, Any?>()
            for ((rawKey, value) in json) {
                val key = rawKey.toString()
                when {
                    key == "loader" && value == "neoforge:composite" -> result["fabric:type"] = "endercore:composite"
                    key == "loader" -> throw IllegalArgumentException("unsupported model loader $value")
                    key.startsWith("neoforge:") -> throw IllegalArgumentException("untranslated key $key")
                    else -> result[key] = translate(value)
                }
            }
            result
        }
        is List<*> -> json.map { translate(it) }
        is String -> if (json.startsWith("neoforge:")) VALUES[json] ?: throw IllegalArgumentException("untranslated value $json") else json
        else -> json
    }
}
