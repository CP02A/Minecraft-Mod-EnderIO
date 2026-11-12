/**
 * The shim allow-list from `docs/fabric-port-plan.md` (section 2, "Shim allow-list"), shared by the `shimReport`
 * tasks and, later, the Fabric projects' `rewriteCommonSources` and the `checkCommonImports` check.
 *
 * Adding an entry needs a reason: it must be a value type or a thin facade with no hooks into vanilla.
 */
object ShimAllowList {
    /** Shim package that replaces `net.neoforged` in the Fabric build (isolation rule 1). */
    const val SHIM_PREFIX = "com.enderio.core.shim.neoforged"

    /** Rewritten to [SHIM_PREFIX]; the shim provides these. */
    val SHIMMED = listOf(
        "net.neoforged.api.distmarker",
        "net.neoforged.fml.LogicalSide",
        "net.neoforged.fml.util.thread.EffectiveSide",
        "net.neoforged.neoforge.registries.DeferredRegister",
        "net.neoforged.neoforge.registries.DeferredHolder",
        "net.neoforged.neoforge.registries.DeferredItem",
        "net.neoforged.neoforge.registries.DeferredBlock",
        "net.neoforged.neoforge.fluids.FluidStack",
        // Value type (fluid holder, amount, component patch) used as a recipe output.
        "net.neoforged.neoforge.fluids.FluidStackTemplate",
        "net.neoforged.neoforge.fluids.SimpleFluidContent",
        "net.neoforged.neoforge.fluids.crafting",
        "net.neoforged.neoforge.common.Tags",
        "net.neoforged.neoforge.common.util.Lazy",
        "net.neoforged.neoforge.common.crafting.SizedIngredient",
        "net.neoforged.neoforge.network.handling.IPayloadContext",
        "net.neoforged.neoforge.network.PacketDistributor",
        "net.neoforged.neoforge.client.network.ClientPacketDistributor",
    )

    /** Kept unchanged; Forge Config API Port provides these under the real names on Fabric. */
    val PASSTHROUGH = listOf(
        "net.neoforged.neoforge.common.ModConfigSpec",
        "net.neoforged.fml.config",
    )
}
