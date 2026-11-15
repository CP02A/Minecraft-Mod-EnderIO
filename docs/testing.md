# Testing Ender IO

| Suite | Source | Command | Needs |
| --- | --- | --- | --- |
| Unit tests | `*/src/test` | `./gradlew test` | nothing |
| Server game tests | `enderio/src/gametest` | `./gradlew :enderio:runGameTestServer` | nothing (headless) |
| Modded conduit game tests | `enderio-modded-conduits/src/gametest` | `./gradlew :enderio-modded-conduits:runGameTestServer` | nothing (loads AE2) |
| Client screenshot tests | `enderio/src/screenshotTest` | `./gradlew :enderio:runClientScreenshotTests` | a GPU / display |
| Screenshot check unit tests | `enderio/src/screenshotCheckTest` | `./gradlew :enderio:screenshotCheckTest` | nothing |
| Jar package check | `buildSrc/.../CheckJarPackagesTask.kt` | `./gradlew checkJarPackages` | a built jar |
| Client source check | `buildSrc/.../ClientSourceChecker.kt` | `./gradlew :enderio:checkClientSources` | nothing |
| buildSrc tests | `buildSrc/src/test` | `./gradlew -p buildSrc test` | nothing |
| Fabric server game tests | `endercore-fabric/src/gametest` | `./gradlew :endercore-fabric:runGametest` | nothing (headless) |
| Fabric client game tests | `endercore-fabric/src/clientGametest` | `./gradlew :endercore-fabric:runClientGametest` | a GPU / display |
| Fabric screenshot scenarios (shared scenarios, Fabric driver) | `enderio-fabric/src/clientGametest` + `enderio/src/screenshotTest` | `./gradlew :enderio-fabric:runClientGametest` (screenshots in `enderio-fabric/runs/clientGametest/screenshots/enderio`, references in `enderio-fabric/src/clientGametest/references`); `-PwithIntegrations -PscreenshotTests=jei,integrations` for JEI/Jade/Trinkets; `-PwithSodium` | a GPU / display |
| Fabric client unit tests (client mixins applied, model logic) | `enderio-fabric/src/test` | `./gradlew :enderio-fabric:test` | nothing (headless) |

`./gradlew check` runs the unit tests, the screenshot check unit tests, the jar package check and the client source
check. All of these run on CI, see [CI](#ci).

## Standard Gradle commands

The same four commands exist in every port (run from the repository root):

| Command | Does |
| --- | --- |
| `./gradlew nonUiTest` | Every test that needs no window: `check` of all five projects (unit tests, `screenshotCheckTest`, jar/isolation checks), the buildSrc tests, the Fabric server game tests (`:endercore-fabric:runGametest`, `:enderio-fabric:runGametest`, `:enderio-fabric:runCompatGametest`), the Fabric and NeoForge compat launches (`runCompatServer`, writes `eula=true` first) and the NeoForge server game tests (`:enderio:runGameTestServer`, `:enderio-modded-conduits:runGameTestServer`). JUnit XML: `*/build/test-results/**/*.xml`. Add `--continue` to run everything even after a failure. |
| `./gradlew uiTest` | All Fabric client game tests (`:endercore-fabric:runClientGametest`, `:enderio-fabric:runClientGametest`); opens the game window. |
| `./gradlew buildFabric` | The Fabric release jar (`enderio-fabric`, EnderCore nested) in `build/dist/fabric/`. |
| `./gradlew buildForge` | The NeoForge release jar (`enderio`, EnderCore and the modded conduits nested) in `build/dist/neoforge/`. |

While `uiTest` runs, the PC stays usable: Fabric's client game test API drops all real keyboard and mouse events and
never grabs or warps the cursor, the test mods' mixins (`src/clientGametest/.../clientgametest/mixin`, test-only)
keep the window from confining the mouse and keep the sound engine off (log line "Client game tests: sound engine
kept off"), and the window does not take the focus when it opens (`SDL_WINDOW_ACTIVATE_WHEN_SHOWN=0`). Not part of
`nonUiTest`: the NeoForge client screenshot tests (`:enderio:runClientScreenshotTests`) and the `-PgametestWithAe2`
and `-PwithIntegrations` variants; run those by hand.

## Client checks without a client

Client code is the part that breaks silently (a label that is not drawn, a magenta sprite) and needs a GPU to see.
Two checks catch the mechanical 26.x pitfalls in `check`, without launching anything:

- **`:enderio:checkClientSources`** (`buildSrc/src/main/kotlin/ClientSourceChecker.kt`, unit tests in
  `buildSrc/src/test/kotlin/ClientSourceCheckerTest.kt`) reads the Java sources of endercore, enderio and
  enderio-modded-conduits:
  - **colours without alpha** in GUI draw calls (`text`, `centeredText`, `fill`, `fillGradient`, `outline`, lines,
    `blit`/`blitSprite` with a colour, `submitText`, endercore's `ItemBarRenderer.renderBar`): int literals,
    `static final int` constants, literals assigned to a local colour variable, both branches of `a ? b : c`, and
    `ChatFormatting.X.getColor()`/`DyeColor#getTextColor`/`getFireworkColor` passed without `ARGB.opaque`. 26.x skips
    text whose alpha is 0, so `0x404040` draws nothing;
  - **missing textures and sprites**: identifier literals (`EnderIO.rl("...")`, `EnderCore.loc`, `Identifier.fromNamespaceAndPath`,
    `withDefaultNamespace`, `parse`) that are textures (`textures/...png`), GUI sprites (`icon/`, `buttons/`, `screen/`,
    `widget/`, `container/`, `hud/`, `conduit_icon/`, ...: `textures/gui/sprites/<id>.png`) or block/item atlas
    sprites and models (`block/`, `item/`: a texture or a model) must exist in `src/main/resources`,
    `src/generated/resources` or, for `minecraft:`, in the Minecraft jar (`build/moddev/artifacts`);
  - **sprite vs. texture mix-ups**: `blitSprite`/`WidgetSprites` given a `textures/...png` path, `blit`/JEI
    `createDrawable` given a sprite id.

  The report is `enderio/build/reports/checkClientSources/report.txt`. A line that is intentionally different gets a
  `// client-check: ignore` comment. Identifiers built at runtime (`"icon/" + name`) are not seen; the enum icon maps
  are covered by the unit test below.
- **`ClientResourceCoverageTests`** (`enderio/src/test/.../tests/client`, part of `:enderio:test`) loads the real
  classes: every translation key held by a `*Lang` class or an `EnumLangMap` must be in the generated `en_us.json`
  (keys below a Lang class prefix that no field uses are printed as possibly dead), key mappings and their category
  must be translated, every `EnumIconMap` icon (`*EnumIcons`) must exist as a GUI sprite, and every conduit
  (`data/enderio/enderio/conduit/*.json`, including the modded conduits) must have its `conduit_icon` sprite, its
  `texture`/`active_texture` block textures and its name.
- **`StandaloneModelCoverageTests`** (same place) covers models loaded by id, which fail silently when the file is
  missing (the hang glider was invisible for that reason). It runs every static `StandaloneModel.Registrar` callback in
  enderio with a recording registrar and adds static `StandaloneModel` fields, so new registrations are covered
  automatically. Each model must exist in `src/main/resources` or `src/generated/resources`, have elements (through
  its parent chain; vanilla parents come from the Minecraft jar in `build/moddev/artifacts`), resolve every face
  texture, and reference existing textures. Every `HangGliderItem` must get a model registered.

## Server game tests

Written with the NeoForge test framework (`net.neoforged.testframework`): a class annotated `@ForEachTest`, static
methods annotated with the framework's `@GameTest` (`net.neoforged.testframework.gametest.GameTest`, not vanilla's,
which no longer exists since game tests became registry-based test instances) and `@TestHolder`. The method either
takes a `DynamicTest` (register a template with `StructureTemplateBuilder`, then `onGameTest(EnderGameTestHelper.class, ...)`)
or directly an `EnderGameTestHelper` together with `@GameTest(template = ...)`.

`./gradlew :enderio:runGameTestServer` starts a game test server with only Ender IO and the `enderio_tests` mod,
runs every test and exits non-zero if a required test fails. Results: `enderio/build/test-results/gameTestServer/`
(JUnit XML, also published by CI). The bundled `enderio-modded-conduits` addon is loaded too, without AE2, so the run
also checks that the addon is harmless when AE2 is missing; `-PgametestWithAe2` adds AE2 and GuideME to the run. `./gradlew :enderio:runGameTestClient` opens a client with the tests loaded; use
`/test` in game and `O`/`M` for the test overlay and manager.

Coverage (`enderio/src/gametest/java/com/enderio/enderio/gametests`):

- `machines`: alloy smelter (alloying and vanilla smelting with power), SAG mill, slicer, soul binder, stirling
  generator (burns fuel, needs a capacitor, charges an adjacent capacitor bank), capacitor banks (store, multiblock
  merge/split).
- `conduits`: item, fluid and energy transfer between blocks, network merging/splitting, breaking; hidden conduits
  (`HiddenConduitTests`: conduits of missing mods such as Mekanism/RS are kept unchanged over save/load, inactive, and
  restored once registered; the test-only conduit `data/enderio_test/enderio/conduit/revived_conduit.json` stands in
  for a re-enabled module).
- `content`: fluid tank, fire crafting, glass variants (placement, light, blast resistance, collision), painted blocks,
  travel anchor targets, soul vial capture/release.
- `transfer`: the bridge between Ender IO's transfer interfaces and the loader's transfer API, both directions (see below).
- `regressions`: one class per fixed GitHub issue.
- `migration`: 1.21.1 data upgrading to 26.x. `WorldMigrationTests` uses handcrafted SNBT; `RealWorldMigrationTests`
  loads saved data files and chunks from a world saved by Ender IO on 1.21.1
  (`src/gametest/resources/enderio_tests/legacy_1_21_1/world`, how it was made: `docs/port-26.3-notes.md` "World migration").

Test-only data (recipes, tags) lives in `enderio/src/gametest/resources/data/enderio_test`.

`./gradlew :enderio-modded-conduits:runGameTestServer` runs the addon's tests (test mod `enderio_modded_conduits_tests`)
with AE2 and GuideME loaded: `AE2ConduitTests` checks that an ME conduit joins two AE2 grid nodes (ME interfaces) into
one grid. Results: `enderio-modded-conduits/build/test-results/gameTestServer/`.

## Client screenshot tests

`./gradlew :enderio:runClientScreenshotTests` boots the real client with Ender IO and the test-only mod
`enderio_screenshot_tests` and then, without any input:

1. waits for the title screen, applies fixed client options (FOV 70, GUI scale 2, no view bobbing, clouds, particles or
   chunk fade-in) and creates a fresh superflat world (`run/screenshot-tests/saves/enderio_screenshot_tests`, fixed seed,
   creative, peaceful), with fixed time (noon), clear weather and no mob spawning;
2. runs each scenario: builds a scene on the server thread, places the camera with `/tp`, waits for chunks to render,
   opens screens where needed and captures the frame (vanilla `Screenshot.takeScreenshot`, 854x480 window);
3. checks every screenshot right away and the game log for model/texture errors;
4. leaves the world and exits with code 0 (passed), 1 (failed) or 2 (timed out, default 25 min, `-Denderio.screenshots.timeout=<seconds>`). A crash also exits
   non-zero.

Afterwards Gradle runs `checkScreenshots`, which verifies the output again outside the game.

Output, all in `enderio/build/screenshots/`:

- `<screenshot>.png`, the captures;
- `manifest.txt`: screenshots the run intended to take (a missing one fails the check);
- `result.txt`: `PASSED` or `FAILED` plus the failures, written by the client; missing means the client crashed;
- `report.txt`: every finding (FAIL / WARN / INFO);
- `diff/<screenshot>.png`: differing pixels in red, when a reference comparison fails.

JUnit XML: `enderio/build/test-results/clientScreenshotTests/TEST-screenshots.xml`. Game log:
`enderio/run/screenshot-tests/logs/latest.log`.

Scenarios (`enderio/src/screenshotTest/java/com/enderio/enderio/screenshottests/scenarios`):

| Scenario | Screenshots | Shows |
| --- | --- | --- |
| `machines` | `machines_front`, `machines_angle` | 15 machines with facing, a running stirling generator |
| `conduits` | `conduits`, `conduits_close` | bundles with item/fluid/energy/redstone conduits, a branch, connections to a chest and a machine, upgraded tiers |
| `decoration` | `decoration`, `decoration_glass` | every glass variant (plain and dyed), painted blocks with different paints, bars, chassis, alloy blocks |
| `power` | `power` | capacitor banks (single, multiblock), solar panel arrays per tier, chargers |
| `items` | `items_hand`, `items_inventory` | Ender IO items in the hotbar, in first-person hand and in the inventory screen |
| `guis` | `gui_alloy_smelter`, `gui_sag_mill`, `gui_stirling_generator`, `gui_capacitor_bank`, `gui_travel_anchor`, `gui_painting_machine` | machine screens opened by right click, with slot contents |
| `world` | `world_fluids`, `world_fluid_tanks`, `world_facades`, `world_facades_hidden`, `world_travel_anchors`, `world_range`, `world_range_inside`, `world_enderman_head` | every Ender IO fluid as a source block over gold (translucency); fluid tanks with fluids and fill levels; facades of each type on conduit lines (grass tint, glass, block breaking overlay) and translucent while holding a yeta wrench; travel anchor outlines (plain, behind a wall, named with an icon) while holding a travel staff; obelisk range boxes, also from inside a box with the machine behind the camera; enderman head on the floor and on a wall |
| `special_items` | `special_items_hand`, `special_items_inventory` | filled fluid tank items (hand and slots), painted items with tinted paints (grass, leaves), facade items, enderman head, travel anchor, glider |
| `world_in_gui` | `gui_io_config`, `gui_io_config_hover`, `gui_enderface` | picture-in-picture block scenes: the alloy smelter's IO config overlay with ghost neighbours, without and with a hovered face; the enderface screen (opened directly, the enderface is behind a feature flag) with fluids and fluid tanks |
| `glider` | `glider_gliding`, `glider_gliding_front` | third person player gliding with an equipped glider, from behind and from the front (player renderer, glider layer, 3D glider model, rotation mixin); also asserts that the glider model is loaded without missing textures and that each frame has at least 600 glider-coloured pixels (`Shots.capture`) |
| `conduit_guis` | `gui_conduit_item`, `gui_conduit_item_slot_tooltip`, `gui_conduit_fluid`, `gui_conduit_energy`, `gui_conduit_redstone` | the conduit screen per base conduit type on a configured connection: insert/extract checkboxes and labels, channels, redstone control, round robin, priority, a filter in the item conduit's extract filter slot, the empty filter slot's tooltip, the conduit selection buttons |
| `all_machine_guis` | `gui_<machine>` (21) | every machine screen `guis` does not open: slice'n'splice, impulse hopper, soul binder, powered spawner, vacuum chest, XP vacuum, crafter, drain, wired/wireless charger, soul engine, XP obelisk, farming station, the five obelisks, VAT, fluid tank, enchanter; with tank/slot contents where they show. Not the niard (behind its feature flag) |
| `filter_guis` | `gui_filter_<type>` (10), `filter_tooltip_item`, `filter_tooltip_fluid` | filter screens opened like a player (sneak + use): basic (configured), advanced, big, big advanced, limited item filters, fluid filter (configured), soul filter, redstone OR/timer/count filters (title, back button, "Inventory" label); the slot list tooltips of configured item and fluid filters |
| `wrench_io_config` | `world_io_config_wrench`, `gui_io_config_wrench` | sag mills whose east/top faces were cycled 1-4 times with the yeta wrench (real clicks): the IO overlay in the world with the wrench in hand, and the IO config overlay of the screen |
| `conduit_probe` | `conduit_probe_hand`, `conduit_probe_copy_paste_hand`, `conduit_probe_copied`, `conduit_probe_tooltip` | the probe's two item models in the hand, the one-line chat message after copying a connection (sneak + use; each conduit's settings are its hover text), its tooltip |
| `item_bars` | `item_bars_hotbar`, `item_bars_inventory`, `item_tooltip_travel_staff`, `item_tooltip_levitation_staff` | item bars after the decorator change: travel staff (full, half, low), levitation staff (energy bar plus the fluid bar decorator), electromagnet, cold fire igniter, glass collision/lighting icons (the stack count stays above them); HUD hotbar, survival inventory and the staff tooltips (energy line; the levitation staff also its fluid line, missing in 1.21.1) |
| `jei` | `jei_<category>` (10), `jei_transfer_alloy_smelter`, `jei_transfer_vat` | JEI at runtime, see below |

The six scenarios added on 2026-11-12 (`conduit_guis` to `item_bars`, 48 shots) were first run the same day,
checked by eye and have references; 89 references in total. Three things they showed were also wrong in 1.21.1 and
are fixed on the port (references updated 2026-11-12): the redstone filter screens had no title and an empty back
button frame, the levitation staff tooltip had no fluid line, and the conduit probe's chat message after copying was
longer than the chat (20+ lines), so `conduit_probe_copied` showed only its end; it is one line now.

### JEI

The screenshot run loads JEI (`screenshotTestRuntimeOnly`, JEI only: Jade's HUD would change the world shots). JEI
starts its runtime once the client has joined the world and received the recipes; the test-only JEI plugin
`screenshottests/jei/ScreenshotJeiPlugin` (found by JEI's `@JeiPlugin` scan like any mod's plugin) keeps the
`IJeiRuntime` and switches the ingredient list overlay off, so the other scenarios' screens only gain JEI's small
corner buttons. `JeiDriver` holds every JEI call (public runtime API: `IRecipeManager` lookups, `IRecipesGui#showTypes`,
`IRecipeTransferManager`), so no JEI class loads unless the `jei` scenario runs. The `jei` scenario:

- checks that the Ender IO categories are exactly the ten expected ones and that each shows as many recipes as the
  server has for the recipe type (enchanter: one per level; soul engine: soul data entries), and at least the number of
  unconditional recipes in `src/generated`;
- opens each category's recipe screen and takes `jei_<category uid path>`;
- runs the recipe transfer handlers (what the "+" button does) for the alloy smelter (JEI's basic handler), the VAT
  (also with "max"), the weather obelisk and the fluid tank, and checks the machine inventories on the server;
- asks every Ender IO transfer handler about **every recipe** of its category while the machine has items in its input
  slots (`jei-transfer-all-<category>`, `JeiDriver#checkAllTransfers`), which is what JEI does for each recipe its
  recipe screen shows over a machine screen: alloy smelter, VAT, weather obelisk and fluid tank after the transfers
  above, then SAG mill, slice'n'splice, soul binder and enchanter (JEI's basic handler, filled with the items of their
  first recipe) and the crafter (vanilla crafting, Ender IO's handler), placed after the screenshots. An internal
  transfer error fails the check. JEI's basic handler also logs an ERROR ("Recipe Transfer helper ... does not work for
  container ...") when its slot checks fail; `LogScanner` fails the run on those for Ender IO menus (see below);
- clicks the JEI recipe click areas on those screens through the normal mouse input path and expects JEI's recipe
  screen; checks that the machine screens have JEI ghost ingredient handlers.

Non-visual checks are reported through `ClientTestContext#check` (they fail the run like a screenshot check). The
results are in the game log (`[screenshot] jei-...`) and in `build/screenshots/junit.xml`.

Options:

- `-PscreenshotTests=machines,guis`: run only these scenarios.
- `-PupdateScreenshotReferences`: write this run's screenshots to `enderio/src/screenshotTest/resources/references`
  instead of comparing. Check every image by eye before committing them.

### What fails a screenshot test

- **Missing texture**: at least 32 magenta-ish pixels (red ≈ blue, green below 1/8 of them; this matches the shaded
  and mip-mapped magenta/black missing texture but not Ender IO's purple textures nor the big item filters' own
  magenta `#FF26FF`).
- **Blank frame**: more than 98 % of the pixels have the same colour.
- **Reference mismatch** (only when `references/<screenshot>.png` exists): more than 2 % of the pixels differ by more
  than 32 in a colour channel. Without a reference the check only warns, so new scenarios do not fail.
- **Log problems**: log entries that mention `enderio` and match a model/texture/blockstate loading warning
  (`Missing textures in model`, `Missing block model`, `Unable to bake model`, `Exception loading blockstate definition`,
  ...; list in `LogScanner`), and JEI's recipe transfer validation errors for an Ender IO menu (`Recipe Transfer helper
  ... does not work for container com.enderio...`; a class in a `com.<namespace>.` package counts as the namespace).
- **Scenario errors**: an exception in a scenario, a screen that does not open, a timeout.

The checks are plain Java (`enderio/src/screenshotCheck`, no Minecraft classes) with unit tests in
`enderio/src/screenshotCheckTest`; `ScreenshotVerifier` also has a command line entry point used by `checkScreenshots`.

### Writing a scenario

Implement `ScreenshotScenario` and add it to `Scenarios.ALL`. Use only the `ClientTestContext` (blocking calls from the
test thread: `runOnServer`, `runOnClient`, `waitTicks`, `waitFor`, `waitForChunksRendered`, `takeScreenshot`), `Scene`
(server-side placement: blocks with facing, painted blocks, conduits placed the way a player places them, machine
inventories, `useItemOn` (e.g. facades), `hold` (main hand item), fluid source blocks, `fillTank`, `showRange`, `breakingProgress`) and `Shots`
(camera, HUD, opening/closing screens, `openScreen` for screens without a menu, `openHeldItemScreen` for item menus
(sneak + use, e.g. filters), `useHeldItemOn` for a real right click on a block face, `hoverSlot` for slot tooltips,
`mouse` to put the cursor at a GUI
position so hover effects are deterministic, `cameraType` for third person). These use vanilla and Ender IO code only (no
loader API), so the same scenarios will run on Fabric.

`Scene.origin()` is the ground at world (0, 0) when the world is first used and stays fixed for the run, so a scenario
builds the same scene whether it runs alone (`-PscreenshotTests=`) or after others. Each scenario calls `scene.reset()`
first and should clean up player state it changed (inventory, game mode, camera type). Two things still make a shot
depend on the scenarios before it: `reset()` clears only |x|, |z| <= 16 (`Scene.RADIUS`), and the decoration scenario's
glass row reaches x = ±18, so keep cameras from seeing past the scene area near the ground; and a creative camera above
the floor may or may not keep flying during a long wait, so put the feet on the floor (eye `1.12` above
`scene.center`). Check a new scenario both alone and in the full run before committing its references.

Screenshots of animated things (fluid textures, the low-power blink) differ by a few hundred pixels between runs; that is
well under the 2 % threshold.

### Running on CI

The `client-tests` job (see [CI](#ci)) runs the screenshot tests on an Xvfb display with Mesa's software renderer
(llvmpipe). Software rendering looks a little different from a GPU, so references for CI should be generated on CI:
run the workflow by hand ("Run workflow" on "Game and Unit Tests") with `update_screenshot_references`, download the
`screenshot-references` artifact, check every image by eye and commit it to
`enderio/src/screenshotTest/resources/references`. Until CI references are committed the job is
`continue-on-error` (it reports, but does not block a merge). If GPU and llvmpipe images differ by more than the 2 %
threshold, the committed references should be the CI ones; local GPU runs then report mismatches and are checked by
eye.

OpenGL on CI: Minecraft 26.3 renders through its RenderPearl backend. With the default setting it tries **OpenGL
first** and falls back to Vulkan only if OpenGL fails (`PreferredGraphicsApi#getBackendsToTry`). The OpenGL backend
(`GlBackend`/`GlDevice`) asks SDL3 for an **OpenGL 3.3 core, forward-compatible** context and refuses anything lower
("Failed to create OpenGL 3.3 context"); the Vulkan backend needs Vulkan 1.2. Mesa's llvmpipe has offered OpenGL 4.5
core since Mesa 20.3, and every `ubuntu-latest` image has a newer Mesa (Ubuntu 24.04: Mesa 24.x/25.x), so llvmpipe is
enough and no Vulkan driver (lavapipe) is needed. Optional extensions Minecraft uses when present
(`GL_ARB_clip_control`, `GL_ARB_buffer_storage`, direct state access, `GL_ARB_separate_shader_objects` in NeoForge's
shaders) are all in llvmpipe. The job prints `glxinfo -B` so the renderer and version are in the log. Two details that
matter: Xvfb needs a 24-bit screen (`-screen 0 1280x1024x24`; the default 8-bit screen has no visual for a core
context), and Minecraft creates its window through SDL3, so the job sets `SDL_VIDEO_DRIVER=x11`.

## Isolation checks (Fabric port)

From `docs/Isolation-rules.md`:

- **Rule 8, jar contents**: `checkJarPackages` (in every project, part of `check`) fails if the jar contains classes
  outside the project's packages: `com.enderio.core` (endercore), `com.enderio.enderio` (enderio),
  `com.enderio.modded_conduits`. Nested jars (Jar-in-Jar) are allowed, shaded classes in foreign packages are not.
  The Fabric project registers the same `CheckJarPackagesTask` for its remapped jar, with the shim packages under
  `com.enderio.<mod>.shim` allowed.
- **Rule 8, compat launch**: dedicated servers with Ender IO plus large or mixin-heavy mods (list and versions:
  `docs/fabric-port-plan.md` section 12.4), each followed by a log check (`CheckLaunchLogTask`,
  `buildSrc/src/main/kotlin/LaunchLogChecker.kt`, unit tests in `buildSrc/src/test`). The check fails if the server
  did not start, on a crash, and on an ERROR entry or a mixin/duplicate/registry WARN entry that mentions Ender IO
  (also in its stack trace); other mods' errors and warnings are listed as findings. The extra mods are in their own
  configuration and source set (`compatMods`/`compat` on Fabric, `compatRuntimeOnly`/`compat` on NeoForge), never
  in the published jars. Each run needs `eula=true` in its run directory's `eula.txt`.

  | Command | Runs | Report |
  | --- | --- | --- |
  | `./gradlew :enderio-fabric:runCompatServer` | Fabric server, stops once started (`endercore.fabric.stopAfterStart`) | `enderio-fabric/build/reports/compatServer/report.txt` |
  | `./gradlew :enderio-fabric:runCompatGametest` | enderio's Fabric game tests with the compat mods loaded | `enderio-fabric/build/reports/compatGametest/report.txt`, `build/test-results/compatGametest/TEST-compatGametest.xml` |
  | `./gradlew :enderio:runCompatServer` | NeoForge server (plus the usual dev mods JEI, Jade, CC: Tweaked, Curios, modded conduits); gets `stop` on its console once it logged "Done" | `enderio/build/reports/compatServer/report.txt` |
  | `./gradlew :endercore-fabric:runServer -PendercoreStopAfterStart`, `./gradlew :enderio-fabric:runServer -PendercoreStopAfterStart` | each mod alone (no log check task; read `runs/server/logs/latest.log`) | |
- **Rule 6, transfer bridges**: `TransferBridgeTests` covers both directions on NeoForge (loader API → Ender IO with
  transaction rollback and commit; Ender IO views → foreign blocks with simulate/execute). Fabric needs the same matrix
  as Fabric game tests once the Fabric project exists:

  | Direction | Items | Fluids | Energy |
  | --- | --- | --- | --- |
  | Fabric API → Ender IO block | `ItemStorage.SIDED` insert/extract into a machine, abort and commit a `Transaction` | `FluidStorage.SIDED` into a tank (droplets ↔ mB conversion: 81000 ↔ 1000) | Team Reborn Energy `EnergyStorage.SIDED` into a capacitor bank |
  | Ender IO → Fabric block | Ender IO's `IItemHandler` view of a vanilla chest via `TransferAdapters` | `IFluidHandler` view of a cauldron | `IEnergyStorage` view of a Team Reborn Energy block (test-only block) |

  Also check that `c:` tags resolve for Ender IO's items on Fabric.

### Fabric client tests

Fabric API's `fabric-client-gametest-api-v1` provides what the NeoForge harness had to build: a
`FabricClientGameTest` entrypoint gets a `ClientGameTestContext` (blocking test-thread API, world builder,
screenshots). The Fabric side then needs only a small adapter:

- `ClientTestContext.waitTicks/waitFor/runOnClient/computeOnClient` → the same `ClientGameTestContext` methods;
- `runOnServer/computeOnServer` → `TestSingleplayerContext.getServer().runOnServer/computeOnServer`;
- the world → `context.worldBuilder().setUseConsistentSettings(true).create()` instead of `TestWorld`;
- `waitForChunksRendered` → `TestSingleplayerContext.getClientWorld().waitForChunksRender()`;
- `takeScreenshot` → `ScreenshotRecorder.capture` (vanilla) or Fabric's `takeScreenshot`, then
  `ScreenshotRecorder.record`, so the same checks, reports and `checkScreenshots` apply.

The scenarios, `Scene`, `Shots`, the checks and `ScreenshotTestRunner` stay shared; only `neoforge/` is loader specific.

Implemented and run (first run 2026-11-12, `docs/fabric-port-plan.md` section 12.5) in
`enderio-fabric/src/clientGametest`: `FabricClientTestDriver` and `EnderIOScreenshotClientGameTest`.

- World and player as in NeoForge's run: vanilla's test world dimensions, seed 1146, player `Dev`.
- Scenarios: default subset `machines,conduits,decoration,power,items,guis,world,world_in_gui`; `-PscreenshotTests=`
  to change it; `all` for every scenario. The list is the shared scenarios plus the Fabric-only `fabric_models`
  (Ender IO buckets and NeoForge composite models), and with `-PwithIntegrations` also `jei` (the shared JEI scenario
  with a Fabric copy of the test JEI plugin) and `integrations` (Jade tooltip on a facade, Trinkets charm slots).
  Run `jei,integrations` on their own: with the integration mods loaded, JEI's buttons and Jade's HUD change the other
  shots.
- References: Fabric's own, `enderio-fabric/src/clientGametest/references` (same checks and 2 % tolerance as on
  NeoForge); `-PupdateScreenshotReferences` rewrites them. They were checked against NeoForge's references when made
  (all within 2 %); NeoForge's GUI shots differ by JEI's buttons, since NeoForge's run always loads JEI.
- `-PwithSodium` adds Sodium (client renderer compat check); it shades next to light-blocking glass differently, so
  two decoration shots exceed the tolerance under Sodium.
- Output: `enderio-fabric/runs/clientGametest/screenshots/enderio/` (`report.txt`, `result.txt`, `junit.xml`,
  `diff/`).

## CI

GitHub Actions, `.github/workflows`. All jobs run on `ubuntu-latest` with Temurin JDK 25 and
`gradle/actions/setup-gradle` (Gradle user home and build cache; pushes to version branches write the cache, pull
requests only read it).

`verify.yml` ("Game and Unit Tests") runs on pushes to and pull requests against the version branches (`1.21.1`,
`26.3`, `26.1-snapshot-1`, ...), and by hand ("Run workflow"):

| Job | Runs | Artifacts |
| --- | --- | --- |
| `build` | `./gradlew build` (unit tests of every project, `checkJarPackages`, `checkInjectedInterfaces`, `checkSharedSources`, `screenshotCheckTest`), then `./gradlew -p buildSrc test` | `test-results-build` |
| `neoforge-gametests` (matrix) | `:enderio:runGameTestServer` (addon loaded, no AE2), the same with `-PgametestWithAe2`, `:enderio-modded-conduits:runGameTestServer` | `test-results-gametests-<variant>` |
| `fabric-gametests` | `:endercore-fabric:runGametest`; `:enderio-fabric:runGametest` once that task exists (skipped with a notice until then); the Fabric compat launch `:enderio-fabric:runCompatServer` (writes `eula.txt` first) | `test-results-gametests-fabric`, `compat-launch-fabric` (report and log) |
| `client-tests` | Xvfb + llvmpipe (see "Running on CI" above): `:enderio:runClientScreenshotTests` (with `checkScreenshots`), `:endercore-fabric:runClientGametest`, `:enderio-fabric:runClientGametest` once it exists. `continue-on-error` until CI references are committed. | `test-results-client`; on failure `screenshots` (`enderio/build/screenshots` incl. `diff/`, `report.txt`, `result.txt`, game logs, Fabric client game test screenshots and logs); with `update_screenshot_references` also `screenshot-references` |

`test-report.yml` ("Test Report") runs after each `verify.yml` run and publishes every `test-results-*` artifact as a
check run named "Test Results (<job>)" (`dorny/test-reporter`, JUnit XML). It is a separate workflow so it gets a
token with write access for pull requests from forks.

Other workflows: `nightly.yml` builds every push to a version branch and uploads the NeoForge jars
(`nightly-build`), `release.yml` builds and publishes to the Rover656 Maven, GitHub Releases, CurseForge and Modrinth when a GitHub
release is published, `codeql.yml` runs CodeQL. None of them publishes the Fabric jar yet.

Run the same locally with `./gradlew build`, `./gradlew -p buildSrc test` and the run tasks above. On Linux without a
display: `xvfb-run -s "-screen 0 1280x1024x24" ./gradlew :enderio:runClientScreenshotTests`.
