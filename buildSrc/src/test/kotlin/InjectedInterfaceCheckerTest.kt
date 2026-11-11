import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes.ACC_ABSTRACT
import org.objectweb.asm.Opcodes.ACC_INTERFACE
import org.objectweb.asm.Opcodes.ACC_PRIVATE
import org.objectweb.asm.Opcodes.ACC_PUBLIC
import org.objectweb.asm.Opcodes.V21
import org.objectweb.asm.Type
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class InjectedInterfaceCheckerTest {

    @TempDir
    lateinit var dir: File

    private val item = "net/minecraft/world/item/Item"
    private val blockEntity = "net/minecraft/world/level/block/entity/BlockEntity"

    // --- class file builders -----------------------------------------------------------------------------------

    private class M(val name: String, val desc: String, val access: Int = ACC_PUBLIC or ACC_ABSTRACT, val annotation: String? = null)
    private class F(val name: String, val annotation: String? = null)

    private fun iface(name: String, vararg methods: M, supers: Array<String> = emptyArray()): Pair<String, ByteArray> {
        val cw = ClassWriter(0)
        cw.visit(V21, ACC_PUBLIC or ACC_INTERFACE or ACC_ABSTRACT, name, null, "java/lang/Object", supers)
        methods.forEach { cw.visitMethod(it.access, it.name, it.desc, null, null).visitEnd() }
        cw.visitEnd()
        return "$name.class" to cw.toByteArray()
    }

    private fun mixin(name: String, target: String, methods: List<M> = emptyList(), fields: List<F> = emptyList(), interfaces: Array<String> = emptyArray()): Pair<String, ByteArray> {
        val cw = ClassWriter(0)
        cw.visit(V21, ACC_PUBLIC or ACC_ABSTRACT, name, null, "java/lang/Object", interfaces)
        cw.visitAnnotation(InjectedInterfaceChecker.MIXIN, false).apply {
            visitArray("value").apply { visit(null, Type.getObjectType(target)); visitEnd() }
            visitEnd()
        }
        methods.forEach { m ->
            val mv = cw.visitMethod(m.access and ACC_ABSTRACT.inv() or ACC_ABSTRACT, m.name, m.desc, null, null)
            m.annotation?.let { mv.visitAnnotation(it, true).visitEnd() }
            mv.visitEnd()
        }
        fields.forEach { f ->
            val fv = cw.visitField(ACC_PRIVATE, f.name, "I", null, null)
            f.annotation?.let { fv.visitAnnotation(it, false).visitEnd() }
            fv.visitEnd()
        }
        cw.visitEnd()
        return "$name.class" to cw.toByteArray()
    }

    private fun zip(entries: Map<String, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip -> entries.forEach { (n, b) -> zip.putNextEntry(ZipEntry(n)); zip.write(b); zip.closeEntry() } }
        return out.toByteArray()
    }

    private fun jar(name: String, entries: Map<String, ByteArray>) = File(dir, name).apply { writeBytes(zip(entries)) }

    private fun modJson(id: String, injected: Map<String, List<String>> = emptyMap(), mixins: List<String> = emptyList()): Pair<String, ByteArray> {
        val inj = injected.entries.joinToString(",") { (t, l) -> "\"$t\": [${l.joinToString(",") { "\"$it\"" }}]" }
        val mix = mixins.joinToString(",") { "\"$it\"" }
        return "fabric.mod.json" to """{"schemaVersion":1,"id":"$id","mixins":[$mix],"custom":{"loom:injected_interfaces":{$inj}}}""".toByteArray()
    }

    private fun mixinConfig(file: String, pkg: String, vararg names: String) =
        file to """{"package":"$pkg","mixins":[${names.joinToString(",") { "\"$it\"" }}]}""".toByteArray()

    private val stackArg = "(Lnet/minecraft/world/item/ItemStack;)"

    // --- tests ---------------------------------------------------------------------------------------------------

    @Test
    fun `prefixed injected interface methods pass`() {
        val mod = jar("mod.jar", mapOf(
            modJson("enderio", mapOf(item to listOf("com/enderio/core/shim/ItemExt"))),
            iface("com/enderio/core/shim/ItemExt", M("enderio\$onItemUseFirst", "${stackArg}Z")),
        ))
        assertEquals(emptyList<Any>(), InjectedInterfaceChecker("enderio$").check(listOf(mod), emptyList()))
    }

    @Test
    fun `unprefixed methods fail unless allowed, including super interfaces`() {
        val mod = jar("mod.jar", mapOf(
            modJson("enderio", mapOf(item to listOf("com/enderio/core/shim/ItemExt"))),
            iface("com/enderio/core/shim/ItemExt", M("onItemUseFirst", "${stackArg}Z"), supers = arrayOf("com/enderio/core/shim/Base")),
            iface("com/enderio/core/shim/Base", M("getModelData", "()Ljava/lang/Object;")),
        ))
        val problems = InjectedInterfaceChecker("enderio$").check(listOf(mod), emptyList())
        assertEquals(2, problems.size, problems.toString())
        assertTrue(problems.all { it.kind == InjectedInterfaceChecker.Problem.Kind.UNPREFIXED })

        val allowed = InjectedInterfaceChecker(
            "enderio$",
            listOf("net.minecraft.world.item.Item#onItemUseFirst(Lnet.minecraft.world.item.ItemStack;)", "net.minecraft.world.item.Item#getModelData"),
        ).check(listOf(mod), emptyList())
        assertEquals(emptyList<Any>(), allowed)
    }

    @Test
    fun `clash with a method another mod injects is reported even when allowed`() {
        val mod = jar("mod.jar", mapOf(
            modJson("enderio", mapOf(item to listOf("com/enderio/core/shim/ItemExt"))),
            iface("com/enderio/core/shim/ItemExt", M("onItemUseFirst", "${stackArg}Z")),
        ))
        // The other shim sits in a nested jar, the way the Fabric API bundle and Connector ship their modules.
        val nested = zip(mapOf(
            modJson("othershim", mapOf(item to listOf("net/neoforged/neoforge/common/extensions/IItemExtension"))),
            iface("net/neoforged/neoforge/common/extensions/IItemExtension", M("onItemUseFirst", "${stackArg}Lnet/minecraft/world/InteractionResult;")),
        ))
        val reference = jar("bundle.jar", mapOf(modJson("bundle"), "META-INF/jars/othershim.jar" to nested))

        val problems = InjectedInterfaceChecker("enderio$", listOf("net.minecraft.world.item.Item#onItemUseFirst"))
            .check(listOf(mod), listOf(reference))
        assertEquals(1, problems.size, problems.toString())
        assertEquals(InjectedInterfaceChecker.Problem.Kind.CLASH, problems.single().kind)
        assertTrue(problems.single().message.contains("IItemExtension"))
    }

    @Test
    fun `mixin members, fields and overwrites`() {
        val pkg = "com/enderio/enderio/mixin"
        val mod = jar("mod.jar", mapOf(
            modJson("enderio", mixins = listOf("enderio.mixins.json")),
            mixinConfig("enderio.mixins.json", "com.enderio.enderio.mixin", "BlockEntityMixin", "ItemMixin"),
            mixin("$pkg/BlockEntityMixin", blockEntity,
                methods = listOf(
                    M("onTick", "()V", annotation = "Lorg/spongepowered/asm/mixin/injection/Inject;"), // handler: ignored
                    M("getLevel", "()Ljava/lang/Object;", annotation = InjectedInterfaceChecker.SHADOW), // shadow: ignored
                    M("helper", "()V", access = ACC_PRIVATE), // private: ignored
                    M("enderio\$getEnergy", "()I"), // prefixed: fine
                    M("getEnergy", "()I"), // public, unprefixed: problem
                ),
                fields = listOf(F("enderio\$cache", InjectedInterfaceChecker.UNIQUE), F("cache")), // second: problem
                interfaces = arrayOf("$pkg/Accessor"),
            ),
            iface("$pkg/Accessor", M("getRemoved", "()Z")), // added through the mixin: problem
            mixin("$pkg/ItemMixin", item, methods = listOf(M("use", "()V", annotation = InjectedInterfaceChecker.OVERWRITE))),
        ))

        val problems = InjectedInterfaceChecker("enderio$").check(listOf(mod), emptyList())
        val kinds = problems.map { it.kind to it.message.substringBefore(' ') }.toSet()
        assertEquals(
            setOf(
                InjectedInterfaceChecker.Problem.Kind.UNPREFIXED to "net.minecraft.world.level.block.entity.BlockEntity#getEnergy()I",
                InjectedInterfaceChecker.Problem.Kind.UNPREFIXED to "net.minecraft.world.level.block.entity.BlockEntity#getRemoved()Z",
                InjectedInterfaceChecker.Problem.Kind.FIELD_NOT_UNIQUE to "com.enderio.enderio.mixin.BlockEntityMixin#cache:",
                InjectedInterfaceChecker.Problem.Kind.OVERWRITE to "com.enderio.enderio.mixin.ItemMixin#use:",
            ),
            kinds,
            problems.joinToString("\n"),
        )
    }

    @Test
    fun `task writes a report and fails on problems`() {
        val good = jar("good.jar", mapOf(
            modJson("enderio", mapOf(item to listOf("a/Ext"))),
            iface("a/Ext", M("enderio\$x", "()V")),
        ))
        val bad = jar("bad.jar", mapOf(
            modJson("enderio", mapOf(item to listOf("a/Ext"))),
            iface("a/Ext", M("x", "()V")),
        ))
        val project = ProjectBuilder.builder().withProjectDir(File(dir, "project")).build()
        val task = project.tasks.register("checkInjectedInterfaces", CheckInjectedInterfacesTask::class.java) {
            modJars.from(good)
            memberPrefix.set("enderio$")
            reportFile.set(File(dir, "report.txt"))
        }.get()

        task.check()
        assertTrue(File(dir, "report.txt").readText().contains("problems: 0"))

        task.modJars.setFrom(bad)
        val error = assertThrows<GradleException> { task.check() }
        assertTrue(error.message!!.contains("Item#x()V"), error.message)
    }
}
