import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ClientSourceCheckerTest {

    private val checker = ClientSourceChecker(
        defaultNamespace = "enderio",
        namespaceByQualifier = mapOf("EnderCore" to "endercore"),
        resources = setOf(
            "assets/enderio/textures/gui/screen/tank.png",
            "assets/enderio/textures/gui/sprites/icon/back.png",
            "assets/enderio/textures/block/overlay/push.png",
            "assets/enderio/models/block/io/input.json",
            "assets/minecraft/textures/gui/sprites/widget/button.png",
        ),
        checkedNamespaces = setOf("enderio", "minecraft"),
    )

    private fun check(code: String) = checker.check(listOf(ClientSourceChecker.SourceFile("A.java", code)))

    @Test
    fun `flags colours without alpha in draw calls`() {
        val problems = check(
            """
            class A {
                static final int GREY = 0x404040;
                static final int OK = 0xFF404040;
                void draw() {
                    g.text(font, title, 1, 2, 4210752, false);   // line 5
                    g.text(font, title, 1, 2, 0xFF404040, false);
                    g.fill(0, 0, 1, 1, GREY);                    // line 7
                    g.fill(0, 0, 1, 1, OK);
                    g.fill(0, 0, 1, 1, -1);
                    g.centeredText(font, text, 1,
                        2, 0x80FF20);                            // line 10 (call starts here)
                    g.text(font, t, 1, 2, ChatFormatting.RED.getColor());
                    g.text(font, t, 1, 2, ARGB.opaque(ChatFormatting.RED.getColor()));
                    g.text(font, t, 1, 2, ok ? 0xFF80FF20 : 0xFF6060);
                    handler.fill(resource, action);
                    g.text(font, t, 1, 2, 0x404040); // client-check: ignore
                }
            }
            """.trimIndent(),
        )
        val colourLines = problems.filter { it.kind == "colour" }.map { it.line }
        assertEquals(listOf(5, 7, 10, 12, 14), colourLines, problems.joinToString("\n"))
    }

    @Test
    fun `follows literals assigned to a colour variable`() {
        val problems = check(
            """
            class A {
                void draw() {
                    int colour = 8453920;
                    if (x) {
                        colour = 0xFFFF6060;
                    }
                    g.centeredText(font, c, 1, 2, colour);
                }
            }
            """.trimIndent(),
        )
        assertEquals(listOf(3), problems.map { it.line }, problems.joinToString("\n"))
    }

    @Test
    fun `flags missing textures and sprites`() {
        val problems = check(
            """
            class A {
                static final Identifier BG = EnderIO.rl("textures/gui/screen/tank.png");
                static final Identifier BG2 = EnderIO.rl("textures/gui/screen/missing.png");
                static final Identifier ICON = EnderIO.rl("icon/back");
                static final Identifier ICON2 = EnderIOAPI.rl("icon/forward");
                static final Identifier OVERLAY = EnderIO.rl("block/overlay/push");
                static final Identifier MODEL = loc("block/io/input");
                static final Identifier VANILLA = Identifier.withDefaultNamespace("widget/button");
                static final Identifier GONE = Identifier.withDefaultNamespace("container/bundle/background");
                static final Identifier OTHER = Identifier.fromNamespaceAndPath("ae2", "icon/x");
                static final Identifier PREFIX = EnderIO.rl("icon/" + name);
                static final Identifier REGISTRY = EnderIO.rl("conduit");
            }
            """.trimIndent(),
        )
        assertEquals(listOf(3, 5, 9), problems.map { it.line }, problems.joinToString("\n"))
        assertTrue(problems.all { it.kind == "resource" })
    }

    @Test
    fun `flags sprite and texture mix-ups`() {
        val problems = check(
            """
            class A {
                static final Identifier BG = EnderIO.rl("textures/gui/screen/tank.png");
                static final Identifier ICON = EnderIO.rl("icon/back");
                void draw() {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, BG, 0, 0, 16, 16);
                    g.blit(RenderPipelines.GUI_TEXTURED, ICON, 0, 0, 0, 0, 16, 16, 256, 256);
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, ICON, 0, 0, 16, 16);
                    g.blit(RenderPipelines.GUI_TEXTURED, BG, 0, 0, 0, 0, 16, 16, 256, 256);
                    var sprites = new WidgetSprites(BG, ICON);
                    var drawable = guiHelper.createDrawable(ICON, 0, 0, 16, 16);
                    var ok = guiHelper.createDrawable(BG, 0, 0, 16, 16);
                }
            }
            """.trimIndent(),
        )
        assertEquals(listOf(5, 6, 9, 10), problems.map { it.line }, problems.joinToString("\n"))
        assertTrue(problems.all { it.kind == "atlas" })
    }

    @Test
    fun `parses int literals`() {
        assertEquals(0x404040L, ClientSourceChecker.parseIntLiteral("4210752"))
        assertEquals(0xFF404040L, ClientSourceChecker.parseIntLiteral("0xFF404040"))
        assertEquals(0xFFFFFFFFL, ClientSourceChecker.parseIntLiteral("-1"))
        assertEquals(0x80FFFFFFL, ClientSourceChecker.parseIntLiteral("-2130706433"))
        assertEquals(0xFFL, ClientSourceChecker.parseIntLiteral("0b1111_1111"))
        assertEquals(null, ClientSourceChecker.parseIntLiteral("colour"))
        assertEquals(null, ClientSourceChecker.parseIntLiteral("0.5F"))
    }
}
