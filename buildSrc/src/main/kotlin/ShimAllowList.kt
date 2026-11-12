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

    /**
     * Fabric only: names that are rewritten to [SHIM_PREFIX] like [SHIMMED], but whose shim classes are **compile
     * stubs** that throw when used. They exist only so endercore's deprecated NeoForge bridges (listed in
     * `endercore/shared-sources-baseline.txt`) compile unchanged on Fabric. They are not part of the shim allow-list:
     * shared code must not use them, which `checkSharedSources` enforces on the NeoForge side. Delete an entry together
     * with its baseline entries.
     */
    val FABRIC_COMPILE_STUBS = listOf(
        // EnderBlockEntity#getSelfCapability/getNeighbouringCapability, BlockEntityTypeDeferredRegister.Builder#capability
        "net.neoforged.neoforge.capabilities.BlockCapability",
        "net.neoforged.neoforge.capabilities.BlockCapabilityCache",
        "net.neoforged.neoforge.capabilities.ICapabilityProvider",
        // EnergyBarDecorator/FluidBarDecorator still implement it; Fabric registers them as ItemDecorators.
        "net.neoforged.neoforge.client.IItemDecorator",
        // FluidDeferredRegister#register(IEventBus), Builder#customFluid, FluidDeferredHolders#type(),
        // FluidModelRegistration.register(RegisterFluidModelsEvent, ...): deprecated fluid bridges (plan phase 3c).
        "net.neoforged.bus.api.IEventBus",
        "net.neoforged.neoforge.fluids.BaseFlowingFluid",
        "net.neoforged.neoforge.fluids.FluidType",
        "net.neoforged.neoforge.client.event.RegisterFluidModelsEvent",
    )

    /** Fabric only: NeoForge platform classes that deprecated shared bridges import, mapped to Fabric stubs. */
    const val NEOFORGE_PLATFORM_PREFIX = "com.enderio.core.platform.neoforge"
    const val FABRIC_LEGACY_PREFIX = "com.enderio.core.platform.fabric.legacy"
    val FABRIC_LEGACY_STUBS = listOf(
        // BlockEntityTypeDeferredRegister.LegacyCapability
        "com.enderio.core.platform.neoforge.NeoForgeCapabilityBridge",
    )
}
