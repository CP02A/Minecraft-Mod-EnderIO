import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LaunchLogCheckerTest {

    private val own = listOf("enderio", "endercore", "com.enderio")
    private val marker = "server started, stopping"

    private fun check(vararg lines: String) = LaunchLogChecker.check(lines.toList(), own, marker)

    @Test
    fun cleanStartPasses() {
        val r = check(
            "[10:00:00] [main/INFO] (Minecraft) Loading 12 mods",
            "[10:00:05] [Server thread/INFO] (EnderCore) endercore: server started, stopping (endercore.fabric.stopAfterStart)",
        )
        assertTrue(r.started)
        assertTrue(r.problems.isEmpty())
        assertEquals(2, r.entries)
    }

    @Test
    fun missingStartIsAProblem() {
        val r = check("[10:00:00] [main/INFO] (Minecraft) Loading 12 mods")
        assertFalse(r.started)
        assertEquals(1, r.problems.size)
    }

    @Test
    fun ownErrorIsAProblemOtherErrorAFinding() {
        val r = check(
            "[10:00:01] [main/ERROR] (Create) Something about create",
            "[10:00:02] [main/ERROR] (Other) Failed to do a thing",
            "\tat com.enderio.enderio.Foo.bar(Foo.java:1)",
            "[12Nov2026 10:00:03.000] [main/INFO] [x/]: $marker",
        )
        assertEquals(1, r.problems.size, r.problems.toString())
        assertTrue(r.problems[0].contains("com.enderio.enderio.Foo"))
        assertEquals(1, r.findings.size)
    }

    @Test
    fun mixinWarningsAreSorted() {
        val r = check(
            "[10:00:01] [main/WARN] (mixin) @Mixin target net.minecraft.Foo was not found enderio.fabric.mixins.json:FooMixin",
            "[10:00:01] [main/WARN] (mixin) Method overwrite conflict in lithium.mixins.json",
            "[10:00:01] [main/WARN] (Minecraft) Some unrelated warning about enderio",
            // Expected by the migration game tests: not a registry clash.
            "[10:00:02] [Server thread/WARN] (LegacySavedDataMigration) Not migrating legacy Ender IO data enderio_traveldata.dat: enderio/traveldata.dat already exists.",
            "[10:00:03] [Server thread/INFO] (x) $marker",
        )
        assertEquals(1, r.problems.size, r.problems.toString())
        assertEquals(1, r.findings.size)
    }

    @Test
    fun ownIdMatchesWholeWordsOnly() {
        val r = check(
            "[10:00:01] [main/ERROR] (x) notenderiox failed",
            "[10:00:03] [Server thread/INFO] (x) $marker",
        )
        assertTrue(r.problems.isEmpty())
        assertEquals(1, r.findings.size)
    }

    @Test
    fun crashReportIsAlwaysAProblem() {
        val r = check(
            "[10:00:03] [Server thread/INFO] (x) $marker",
            "---- Minecraft Crash Report ----",
        )
        assertEquals(1, r.problems.size)
    }
}
