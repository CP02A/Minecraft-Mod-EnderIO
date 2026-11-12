import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import org.gradle.api.GradleException
import java.io.File

class ShimImportRewriterTest {

    private val rewriter = ShimImportRewriter(
        toPrefix = "com.enderio.core.shim.neoforged",
        shimmed = listOf(
            "net.neoforged.neoforge.registries.DeferredRegister",
            "net.neoforged.neoforge.registries.DeferredHolder",
            "net.neoforged.neoforge.common.Tags",
            "net.neoforged.api.distmarker",
            "net.neoforged.neoforge.network.handling",
        ),
        passthrough = listOf(
            "net.neoforged.neoforge.common.ModConfigSpec",
            "net.neoforged.fml.config",
        ),
    )

    @Test
    fun `rewrites shimmed imports and keeps passthrough imports`() {
        val source = """
            package com.enderio.core.example;

            import net.neoforged.neoforge.registries.DeferredRegister;
            import net.neoforged.neoforge.common.ModConfigSpec;
            import net.neoforged.fml.config.ModConfig;
            import static net.neoforged.neoforge.common.Tags.Items.INGOTS;
            import net.neoforged.api.distmarker.*;
            import net.neoforged.neoforge.network.handling.IPayloadContext;
        """.trimIndent()

        val result = rewriter.rewrite(source)

        assertEquals(
            """
            package com.enderio.core.example;

            import com.enderio.core.shim.neoforged.neoforge.registries.DeferredRegister;
            import net.neoforged.neoforge.common.ModConfigSpec;
            import net.neoforged.fml.config.ModConfig;
            import static com.enderio.core.shim.neoforged.neoforge.common.Tags.Items.INGOTS;
            import com.enderio.core.shim.neoforged.api.distmarker.*;
            import com.enderio.core.shim.neoforged.neoforge.network.handling.IPayloadContext;
            """.trimIndent(),
            result.text,
        )
        assertEquals(4, result.rewritten)
        assertTrue(result.violations.isEmpty())
    }

    @Test
    fun `rewrites fully qualified references in code`() {
        val result = rewriter.rewrite(
            "class A { net.neoforged.neoforge.registries.DeferredHolder<Item, Item> x = " +
                "net.neoforged.neoforge.common.Tags.Items.INGOTS; }"
        )
        assertEquals(
            "class A { com.enderio.core.shim.neoforged.neoforge.registries.DeferredHolder<Item, Item> x = " +
                "com.enderio.core.shim.neoforged.neoforge.common.Tags.Items.INGOTS; }",
            result.text,
        )
    }

    @Test
    fun `leaves strings, text blocks, chars and comments alone`() {
        val source = """
            // see net.neoforged.neoforge.registries.DeferredRegister
            /* net.neoforged.bus.api.SubscribeEvent */
            @Mixin(targets = "net.neoforged.neoforge.registries.DeferredRegister")
            class A {
                String s = "net.neoforged.neoforge.common.Tags \" net.neoforged.x";
                String t = ""${'"'}
                    net.neoforged.bus.api.IEventBus
                    ""${'"'};
                char c = '"';
                net.neoforged.neoforge.common.Tags.Items i;
            }
        """.trimIndent()
        val result = rewriter.rewrite(source)
        assertEquals(source.replace("net.neoforged.neoforge.common.Tags.Items i", "com.enderio.core.shim.neoforged.neoforge.common.Tags.Items i"), result.text)
        assertEquals(1, result.rewritten)
        assertTrue(result.violations.isEmpty(), result.violations.toString())
    }

    @Test
    fun `reports references the shim does not cover with line numbers`() {
        val source = "package a;\n\nimport net.neoforged.bus.api.SubscribeEvent;\nimport net.neoforged.neoforge.registries.DeferredBlock;\n"
        val result = rewriter.rewrite(source)
        assertEquals(
            listOf(
                ShimImportRewriter.Violation(3, "net.neoforged.bus.api.SubscribeEvent"),
                ShimImportRewriter.Violation(4, "net.neoforged.neoforge.registries.DeferredBlock"),
            ),
            result.violations,
        )
        assertEquals(source, result.text)
    }

    @Test
    fun `wildcard import of a partly shimmed package is a violation`() {
        // Only DeferredRegister/DeferredHolder are shimmed, the rest of the package is not.
        val result = rewriter.rewrite("import net.neoforged.neoforge.registries.*;")
        assertEquals(1, result.violations.size)
        // A package split between shim and passthrough cannot be rewritten as one either.
        val split = ShimImportRewriter(
            toPrefix = "x.shim",
            shimmed = listOf("net.neoforged.neoforge.common"),
            passthrough = listOf("net.neoforged.neoforge.common.ModConfigSpec"),
        )
        assertEquals(1, split.rewrite("import net.neoforged.neoforge.common.*;").violations.size)
        assertTrue(split.rewrite("import net.neoforged.neoforge.common.Tags;").violations.isEmpty())
    }

    @Test
    fun `does not match lookalike names`() {
        val source = "import net.neoforgedx.Foo; import com.net.neoforged.Bar; int net = 1; Object o = this.net.neoforged;"
        val result = rewriter.rewrite(source)
        assertEquals(source, result.text)
        assertTrue(result.violations.isEmpty(), result.violations.toString())
    }

    @Test
    fun `task copies sources, rewrites java files and fails on violations`(@TempDir dir: File) {
        val src = File(dir, "src").apply { mkdirs() }
        File(src, "a/b/A.java").apply { parentFile.mkdirs() }
            .writeText("package a.b;\nimport net.neoforged.neoforge.common.Tags;\nclass A {}\n")
        File(src, "a/b/notes.txt").writeText("net.neoforged.neoforge.common.Tags")

        val project = ProjectBuilder.builder().withProjectDir(File(dir, "project")).build()
        val task = project.tasks.register("rewrite", RewriteShimImportsTask::class.java) {
            sourceDirs.from(src)
            toPrefix.set("com.enderio.core.shim.neoforged")
            shimmed.add("net.neoforged.neoforge.common.Tags")
            outputDir.set(File(dir, "out"))
            reportFile.set(File(dir, "report.txt"))
        }.get()

        task.rewrite()
        assertEquals(
            "package a.b;\nimport com.enderio.core.shim.neoforged.neoforge.common.Tags;\nclass A {}\n",
            File(dir, "out/a/b/A.java").readText(),
        )
        assertEquals("net.neoforged.neoforge.common.Tags", File(dir, "out/a/b/notes.txt").readText())
        assertTrue(File(dir, "report.txt").readText().contains("rewritten references: 1"))

        File(src, "a/b/B.java").writeText("import net.neoforged.bus.api.SubscribeEvent;")
        val error = assertThrows<GradleException> { task.rewrite() }
        assertTrue(error.message!!.contains("net.neoforged.bus.api.SubscribeEvent"))
        assertTrue(File(dir, "report.txt").readText().contains("a/b/B.java line 1"))

        task.failOnViolation.set(false)
        task.rewrite()
        assertFalse(File(dir, "out/a/b/B.java").readText().contains("shim"))
        assertTrue(File(dir, "report.txt").readText().contains("      1      1  a.b"))

        // Report-only mode writes the report but no sources.
        task.writeSources.set(false)
        task.rewrite()
        assertFalse(File(dir, "out/a/b/B.java").exists())
        assertTrue(File(dir, "report.txt").readText().contains("unshimmed net.neoforged references: 1 in 1 of 2 files"))

        // Excluded files are skipped entirely.
        task.excludedFiles.add("a/b/B.java")
        task.rewrite()
        assertTrue(File(dir, "report.txt").readText().contains("unshimmed net.neoforged references: 0 in 0 of 1 files"))

        // Excluded packages are skipped entirely.
        task.excludedPackages.add("a.b")
        task.rewrite()
        assertTrue(File(dir, "report.txt").readText().contains("unshimmed net.neoforged references: 0 in 0 of 0 files"))
    }

    @Test
    fun `summary groups unshimmed references by package`() {
        fun v(vararg names: String) = names.mapIndexed { i, n -> ShimImportRewriter.Violation(i + 1, n) }
        val violations = mapOf(
            "com/enderio/enderio/content/conduits/A.java" to v("net.neoforged.bus.api.SubscribeEvent", "net.neoforged.bus.api.IEventBus"),
            "com/enderio/enderio/content/conduits/model/B.java" to v("net.neoforged.bus.api.SubscribeEvent"),
            "com/enderio/enderio/init/C.java" to v("net.neoforged.neoforge.capabilities.Capabilities"),
            "D.java" to v("net.neoforged.bus.api.*"),
        )

        assertEquals(
            listOf(
                RewriteShimImportsTask.PackageCount("com.enderio.enderio.content.conduits", 1, 2),
                RewriteShimImportsTask.PackageCount("(default package)", 1, 1),
                RewriteShimImportsTask.PackageCount("com.enderio.enderio.content.conduits.model", 1, 1),
                RewriteShimImportsTask.PackageCount("com.enderio.enderio.init", 1, 1),
            ),
            RewriteShimImportsTask.summarize(violations, 0),
        )
        assertEquals(
            listOf(
                RewriteShimImportsTask.PackageCount("com.enderio.enderio.content", 2, 3),
                RewriteShimImportsTask.PackageCount("(default package)", 1, 1),
                RewriteShimImportsTask.PackageCount("com.enderio.enderio.init", 1, 1),
            ),
            RewriteShimImportsTask.summarize(violations, 4),
        )
        assertEquals(
            listOf("net.neoforged.bus.api.SubscribeEvent" to 2, "net.neoforged.bus.api" to 1),
            RewriteShimImportsTask.topNames(violations, 2),
        )
    }

    @Test
    fun `baseline allows known references and reports new and stale ones`() {
        val baseline = RewriteShimImportsTask.parseBaseline(
            """
            # Deprecated facade, removed in phase 3b
            com/enderio/core/A.java: net.neoforged.bus.api.IEventBus   # trailing comment

            com/enderio/core/B.java: net.neoforged.neoforge.fluids.FluidType
            """.trimIndent()
        )
        assertEquals(
            setOf(
                "com/enderio/core/A.java: net.neoforged.bus.api.IEventBus",
                "com/enderio/core/B.java: net.neoforged.neoforge.fluids.FluidType",
            ),
            baseline,
        )

        val violations = mapOf(
            "com/enderio/core/A.java" to listOf(
                ShimImportRewriter.Violation(3, "net.neoforged.bus.api.IEventBus"),
                ShimImportRewriter.Violation(4, "net.neoforged.bus.api.SubscribeEvent"),
            ),
            "com/enderio/core/C.java" to listOf(ShimImportRewriter.Violation(7, "net.neoforged.bus.api.IEventBus")),
        )

        assertEquals(
            mapOf(
                "com/enderio/core/A.java" to listOf(ShimImportRewriter.Violation(4, "net.neoforged.bus.api.SubscribeEvent")),
                "com/enderio/core/C.java" to listOf(ShimImportRewriter.Violation(7, "net.neoforged.bus.api.IEventBus")),
            ),
            RewriteShimImportsTask.newViolations(violations, baseline),
        )
        assertEquals(
            listOf("com/enderio/core/B.java: net.neoforged.neoforge.fluids.FluidType"),
            RewriteShimImportsTask.staleBaselineEntries(violations, baseline),
        )
        assertThrows<IllegalArgumentException> { RewriteShimImportsTask.parseBaseline("no separator here") }
    }
}
