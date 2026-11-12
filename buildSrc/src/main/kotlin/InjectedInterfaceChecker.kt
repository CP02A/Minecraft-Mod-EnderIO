import groovy.json.JsonSlurper
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Finds members a Fabric mod adds to vanilla (or other foreign) classes and checks them against isolation rules 4 and 5
 * (see `docs/Isolation-rules.md`, `docs/fabric-port-plan.md`).
 *
 * A member is "contributed" to a target class when
 *
 * - an interface listed for the target in `fabric.mod.json` `custom."loom:injected_interfaces"` declares it
 *   (abstract or default, also inherited from super interfaces found in the same jars), or
 * - a mixin class (from the mixin configs named in `fabric.mod.json` `mixins`) targeting it declares a non-private
 *   method that is not an injector handler or `@Shadow`, or implements an interface that declares it.
 *
 * Rules checked for the mod's own jars:
 *
 * 1. Every contributed method is named with [memberPrefix] (e.g. `enderio$`) or listed in [allowedMembers] as
 *    `target#name` or `target#name(argdesc)` (dotted or internal target names). Allowed entries are meant for methods
 *    that must keep the exact NeoForge signature.
 * 2. No contributed method has the same target, name and argument types as one contributed by a reference jar
 *    (Fabric API, other mods, other NeoForge shims), whether prefixed/allowed or not. Nested jars
 *    (`META-INF/jars/` and `META-INF/jarjar/`) are scanned too, so the Fabric API bundle can be passed as is.
 * 3. Fields a mixin adds are `@Unique` (or `@Shadow`).
 * 4. No `@Overwrite` (rule 5).
 *
 * This is a static check over the jars; it does not apply mixins. Inheritance between targets (a member added to
 * `Entity` and one added to `LivingEntity`) is not resolved, and reference mixins are only seen if their configs are
 * listed in their `fabric.mod.json`.
 */
class InjectedInterfaceChecker(
    val memberPrefix: String,
    val allowedMembers: List<String> = emptyList(),
    /**
     * Also check the nested jars of the mod jars as the mod's own. Off when a mod nests another mod that has its own
     * prefix and check (enderio-fabric nests endercore-fabric; pass that jar as a reference instead).
     */
    val checkNestedModJars: Boolean = true,
) {
    data class Member(val target: String, val name: String, val descriptor: String, val source: String) {
        val argumentDescriptor: String get() = descriptor.substringBefore(')') + ")"
        override fun toString() = "${target.replace('/', '.')}#$name$descriptor (from ${source.replace('/', '.')})"
    }

    data class Problem(val kind: Kind, val message: String) {
        enum class Kind { UNPREFIXED, CLASH, FIELD_NOT_UNIQUE, OVERWRITE }
        override fun toString() = "[$kind] $message"
    }

    data class Contributions(val methods: List<Member>, val problems: List<Problem>)

    fun check(modJars: Collection<File>, referenceJars: Collection<File>): List<Problem> {
        val own = collect(modJars.map { Archive.read(it) }, checkNestedModJars)
        val reference = collect(referenceJars.map { Archive.read(it) })
        val problems = own.problems.toMutableList()

        // Descriptors contain no dots, so converting the whole entry to internal names is safe.
        val allowed = allowedMembers.map { it.trim().replace('.', '/') }.toSet()
        for (m in own.methods.distinctBy { Triple(it.target, it.name, it.descriptor) }) {
            val key = "${m.target}#${m.name}"
            if (!m.name.startsWith(memberPrefix) && key !in allowed && "$key${m.argumentDescriptor}" !in allowed) {
                problems += Problem(Problem.Kind.UNPREFIXED, "$m: name it $memberPrefix${m.name} or allow it explicitly")
            }
        }
        val byKey = reference.methods.groupBy { Triple(it.target, it.name, it.argumentDescriptor) }
        for (m in own.methods) {
            byKey[Triple(m.target, m.name, m.argumentDescriptor)]?.forEach { other ->
                problems += Problem(Problem.Kind.CLASH, "$m clashes with $other")
            }
        }
        return problems.distinct()
    }

    fun collect(archives: List<Archive>, nested: Boolean = true): Contributions {
        val classes = archives.flatMap { it.allClasses() }.associateBy { it.name }
        val methods = mutableListOf<Member>()
        val problems = mutableListOf<Problem>()

        for (archive in if (nested) archives.flatMap { it.withNested() } else archives) {
            val json = archive.fabricModJson() ?: continue
            @Suppress("UNCHECKED_CAST")
            val injected = ((json["custom"] as? Map<String, Any?>)?.get("loom:injected_interfaces") as? Map<String, List<String>>).orEmpty()
            for ((target, interfaces) in injected) {
                for (itf in interfaces) methods += interfaceMethods(itf, target, classes, itf)
            }
            for (config in mixinConfigs(json)) {
                val configJson = archive.text(config)?.let { JsonSlurper().parseText(it) as Map<*, *> } ?: continue
                val pkg = (configJson["package"] as? String).orEmpty()
                val names = listOf("mixins", "client", "server").flatMap { (configJson[it] as? List<*>).orEmpty() }.map { it.toString() }
                for (simple in names) {
                    val node = classes["$pkg.$simple".replace('.', '/')] ?: continue
                    mixinMembers(node, classes, methods, problems)
                }
            }
        }
        return Contributions(methods, problems)
    }

    private fun mixinConfigs(json: Map<*, *>): List<String> = (json["mixins"] as? List<*>).orEmpty().mapNotNull {
        when (it) {
            is String -> it
            is Map<*, *> -> it["config"] as? String
            else -> null
        }
    }

    private fun interfaceMethods(itf: String, target: String, classes: Map<String, ClassNode>, source: String): List<Member> {
        val node = classes[itf] ?: return emptyList()
        val own = node.methods
            .filter { it.access and (Opcodes.ACC_STATIC or Opcodes.ACC_PRIVATE or Opcodes.ACC_SYNTHETIC) == 0 && it.name != "<clinit>" }
            .map { Member(target, it.name, it.desc, source) }
        return own + node.interfaces.flatMap { interfaceMethods(it, target, classes, source) }
    }

    private fun mixinMembers(node: ClassNode, classes: Map<String, ClassNode>, methods: MutableList<Member>, problems: MutableList<Problem>) {
        val mixin = annotations(node.visibleAnnotations, node.invisibleAnnotations).firstOrNull { it.desc == MIXIN } ?: return
        val targets = mutableListOf<String>()
        annotationValue(mixin, "value")?.let { v -> (v as List<*>).forEach { targets += (it as Type).internalName } }
        annotationValue(mixin, "targets")?.let { v -> (v as List<*>).forEach { targets += it.toString().replace('.', '/') } }

        for (target in targets) {
            for (method in node.methods) {
                if (method.name == "<init>" || method.name == "<clinit>") continue
                val ann = annotations(method.visibleAnnotations, method.invisibleAnnotations).map { it.desc }
                if (OVERWRITE in ann) {
                    problems += Problem(Problem.Kind.OVERWRITE, "${node.name.replace('/', '.')}#${method.name}: @Overwrite is not allowed (rule 5)")
                    continue
                }
                if (ann.any { it == SHADOW || it in HANDLERS }) continue
                if (method.access and (Opcodes.ACC_PRIVATE or Opcodes.ACC_SYNTHETIC) != 0) continue
                // Mixin renames non-public @Unique methods on conflict; public ones it cannot rename, so they count.
                if (UNIQUE in ann && method.access and Opcodes.ACC_PUBLIC == 0) continue
                // @Accessor/@Invoker methods in accessor interfaces are added to the target as well, so they count.
                methods += Member(target, method.name, method.desc, node.name)
            }
            for (itf in node.interfaces) methods += interfaceMethods(itf, target, classes, itf)
            for (field in node.fields) {
                val ann = annotations(field.visibleAnnotations, field.invisibleAnnotations).map { it.desc }
                if (SHADOW in ann || UNIQUE in ann) continue
                problems += Problem(Problem.Kind.FIELD_NOT_UNIQUE, "${node.name.replace('/', '.')}#${field.name}: mixin fields must be @Unique (rule 4)")
            }
        }
    }

    private fun annotations(vararg lists: List<AnnotationNode>?): List<AnnotationNode> = lists.flatMap { it.orEmpty() }

    private fun annotationValue(node: AnnotationNode, key: String): Any? {
        val values = node.values ?: return null
        for (i in values.indices step 2) if (values[i] == key) return values[i + 1]
        return null
    }

    /** A jar (or a nested jar read from memory) with its nested jars. */
    class Archive(val name: String, private val entries: Map<String, ByteArray>) {
        fun allClasses(): List<ClassNode> = withNested().flatMap { a ->
            a.entries.filterKeys { it.endsWith(".class") && !it.startsWith("META-INF/versions/") }.values.map { bytes ->
                ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES) }
            }
        }

        fun withNested(): List<Archive> = listOf(this) + entries
            .filterKeys { (it.startsWith("META-INF/jars/") || it.startsWith("META-INF/jarjar/")) && it.endsWith(".jar") }
            .flatMap { (path, bytes) -> fromBytes("$name!/$path", bytes).withNested() }

        fun text(path: String): String? = entries[path]?.toString(Charsets.UTF_8)

        fun fabricModJson(): Map<*, *>? = text("fabric.mod.json")?.let { JsonSlurper().parseText(it) as Map<*, *> }

        companion object {
            fun read(file: File): Archive = fromBytes(file.name, file.readBytes())

            fun fromBytes(name: String, bytes: ByteArray): Archive {
                val entries = linkedMapOf<String, ByteArray>()
                ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
                    }
                }
                return Archive(name, entries)
            }
        }
    }

    companion object {
        const val MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;"
        const val SHADOW = "Lorg/spongepowered/asm/mixin/Shadow;"
        const val UNIQUE = "Lorg/spongepowered/asm/mixin/Unique;"
        const val OVERWRITE = "Lorg/spongepowered/asm/mixin/Overwrite;"

        /** Injector handlers are merged under generated unique names, so their own names never clash. */
        val HANDLERS = setOf(
            "Lorg/spongepowered/asm/mixin/injection/Inject;",
            "Lorg/spongepowered/asm/mixin/injection/Redirect;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArg;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;",
            "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",
            "Lcom/llamalad7/mixinextras/injector/ModifyExpressionValue;",
            "Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;",
            "Lcom/llamalad7/mixinextras/injector/ModifyReceiver;",
            "Lcom/llamalad7/mixinextras/injector/WrapWithCondition;",
            "Lcom/llamalad7/mixinextras/injector/v2/WrapWithCondition;",
            "Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;",
            "Lcom/llamalad7/mixinextras/injector/wrapmethod/WrapMethod;",
        )
    }
}
