import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import java.io.File
import java.util.zip.ZipFile

/**
 * Copies the classes of library jars into [outputDir], moving them (and every reference between them) from one
 * package prefix to another (isolation rule 2: a bundled library must not be replaceable by another mod's copy).
 *
 * Only classes whose package matches a key of [relocations] are copied; other entries (manifests, resources) are
 * dropped. The mod's own sources must reference the new package (the Fabric builds rewrite them when they copy the
 * shared sources, see `RewriteShimImportsTask`).
 *
 * ```
 * val relocateGraphLib = tasks.register<RelocateClassesTask>("relocateGraphLib") {
 *     jars.from(graphLibConfiguration)
 *     relocations.put("dev.gigaherz.graph3", "com.enderio.enderio.shadow.graph3")
 *     outputDir.set(layout.buildDirectory.dir("relocated/graphlib"))
 * }
 * ```
 */
abstract class RelocateClassesTask : DefaultTask() {

    @get:Classpath
    abstract val jars: ConfigurableFileCollection

    /** Dotted package prefix to dotted replacement, e.g. `dev.gigaherz.graph3` -> `com.enderio.enderio.shadow.graph3`. */
    @get:Input
    abstract val relocations: MapProperty<String, String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    init {
        group = "build"
        description = "Copies library classes into a relocated package."
    }

    /** Maps internal names (`a/b/C`) by package prefix. */
    class PrefixRemapper(relocations: Map<String, String>) : Remapper() {
        private val prefixes = relocations.entries
            .map { (from, to) -> from.replace('.', '/') + "/" to to.replace('.', '/') + "/" }
            .sortedByDescending { it.first.length }

        fun relocate(internalName: String): String? =
            prefixes.firstOrNull { internalName.startsWith(it.first) }
                ?.let { (from, to) -> to + internalName.removePrefix(from) }

        override fun map(internalName: String): String = relocate(internalName) ?: internalName
    }

    @TaskAction
    fun relocate() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()
        val remapper = PrefixRemapper(relocations.get())
        var count = 0

        for (jar in jars.files) {
            ZipFile(jar).use { zip ->
                for (entry in zip.entries()) {
                    if (entry.isDirectory || !entry.name.endsWith(".class")) continue
                    val internalName = entry.name.removeSuffix(".class")
                    val target = remapper.relocate(internalName) ?: continue
                    val reader = ClassReader(zip.getInputStream(entry).use { it.readBytes() })
                    val writer = ClassWriter(0)
                    reader.accept(ClassRemapper(writer, remapper), 0)
                    val file = File(out, "$target.class")
                    file.parentFile.mkdirs()
                    file.writeBytes(writer.toByteArray())
                    count++
                }
            }
        }

        logger.lifecycle("Relocated $count classes into $out")
    }
}
