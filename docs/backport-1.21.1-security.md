# Fixes that also apply to 1.21.1 (not backported)

The 26.3 port review found these bugs. The released `1.21.1` code has them too. They were fixed on `port/26.3` and
**deliberately not backported** (decision 2026-11-12). Use this list if a 1.21.1 release is planned later.

## Exploits: a modified client can cheat

| Bug | Impact | Fixed in (port/26.3) | Test |
| --- | --- | --- | --- |
| `ServerboundUpdateCrafterTemplatePacket` writes every stack the client sends, starting at the crafter's ghost slots, so extra entries spill into the preview slot and the player's inventory | **Item creation** (the test created 192 diamonds) | a6441816d | `ServerboundPacketValidationTests` |
| `MachinePayloadHandler.handleTransferItems` (JEI "+" transfer) takes items from any slot after the target range, including ghost slots, without menu or slot-range checks | **Item duplication** | a6441816d | `ServerboundPacketValidationTests` |
| `ServerboundCycleIOConfigPacket` changes IO modes at any position and can load unloaded chunks | Remote changes to other players' machines, forced chunk loading | a6441816d | `ServerboundPacketValidationTests` |
| `ClientboundDataSlotChange` (sent by the client) changes any Ender IO block entity in the level, with no distance check, and loads chunks | Remote changes to any machine, forced chunk loading | 212f4bc01 | `ServerboundPacketValidationTests` |
| The same packet can move travel anchor and enderface targets to any position; anchor names have no length limit | Teleport-target spoofing, oversized names | 212f4bc01 | `ServerboundPacketValidationTests` |
| The ghost slot packet writes the client's stack directly, bypassing `mayPlace` and the slot count limit | Invalid items and stack sizes in machines | 212f4bc01 | `ServerboundPacketValidationTests` |
| The enderface interaction handler doesn't check `isLoaded` | Forced chunk loading | 212f4bc01 | — |

## Robustness (players can only kick themselves)

These are all fixed in 212f4bc01:

- A negative slot index in the ghost slot, item filter and fluid filter packets throws an exception.
- The coordinate name packet casts whatever menu is open, which can throw `ClassCastException`.
- `tryOpenFilterMenu` doesn't check the slot, and a `SetConduitConnectionConfigPacket` for the wrong conduit type throws.
- The count filter and timer filter accept negative values, after which the item can't be saved. The timer codec also saves `maxTicks` into the `ticks` field.

## Gameplay bugs

| Bug | Fixed in (port/26.3) | Note |
| --- | --- | --- |
| Loading data into a live conduit bundle (structures, schematics, `/data merge`) creates no network nodes, so removed conduits keep stale nodes and added conduits have none | 03060bb3d, 7665a7788 | In 1.21.1 nodes are only made in `setLevel`, so the fix needs adapting |
| `CapacitorBankNetwork.init` adds every block position twice when a bank loads from saved data | 5041530f7 | A 4-block bank reports 8 positions |
| `ConduitProbeItem` names conduits with `item.<ns>.conduit.<path>`, a key that doesn't exist | 84c172041 | Should be `conduit.<ns>.<path>` |
| The enderface/niard block items don't carry their block's feature flag | 8107fb11b | Only becomes visible in 26.3, where vanilla relies on item flags |
| A conduit bundle with a conduit that is not registered (an addon or its mod removed) fails to load as a whole, losing every conduit, facade and filter in it | 373e2aaa2 | 26.3 keeps such conduits as hidden conduits (data kept and restored later); a 1.21.1 fix could do the same or at least skip the unknown entry |
| Breaking an empty conduit bundle (no conduits, no facade) throws in `ConduitBundleBlock#onDestroyedByPlayer` (`getConduits().getFirst()`) | 373e2aaa2 | Only reachable with bugged bundles on 1.21.1 |
| The `enderio:farming_station` feature flag and pack exist, but the block was never tied to them | e95a7efdb | Removing them on 1.21.1 needs the same `level.dat` handling (`RetiredFeatureFlags`): vanilla resets all flags of a world with an unknown flag |
| `MachinePayloadHandler.handleTransferItems` skips empty recipe slots, so the VAT, weather obelisk and fluid tank transfer buttons never fill empty slots | f39cb8675 | Functional, not security |

## Found, not fixed anywhere

- LaserIO integration: the compare-components flag looks inverted (the integration isn't compiled on 26.3).

Before backporting, check the commit diffs: the 26.3 code differs (transfer API, save API, packets), so each fix
has to be adapted, not cherry-picked.
