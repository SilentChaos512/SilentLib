# Changelog

## [26.4-14.0.0] - Unreleased
- Ported to Minecraft 26.4 and NeoForge 26.4
### Added
- `DataResourceManager`, a reload listener which loads and decodes JSON files from a data pack folder (moved from
  Silent Gear, so Power Scale and Treasure Bags can share it). Also adds `DataResourcesPayload` for syncing values to
  clients and `DataResourceException`.
### Changed
- **Breaking:** `WorldUtils.getTileEntities`, `getTileEntitiesInArea` and `getTileEntitiesInSphere` are renamed to
  `getBlockEntities`, `getBlockEntitiesInArea` and `getBlockEntitiesInSphere` to match current Minecraft names.
- `InventoryUtils.createPlayerSlots` now tags slots with `Slot.Section.INVENTORY` / `Slot.Section.HOTBAR`.
- `SlotOutputOnly` defaults to `Slot.Section.RESULT`; a new constructor accepts a custom `Slot.Section`.
- `DimensionFilterPlacement` implements the new `PlacementModifier#modifyXzDomain` (domain unchanged).
- Requires NeoForge 26.4.0.25-beta or newer.
- `DebugRenderOverlay` listens to NeoForge's renamed `RenderHudLayerEvent` (was `RenderGuiLayerEvent`).
### Deprecated
- `LibItemTagsProvider(PackOutput, CompletableFuture, String)`: NeoForge's item tag provider no longer takes a mod ID,
  so `modId` is ignored. Use the new two-argument constructor.
### Fixed
- `DisplayNBTScreen` entries are drawn at their row position instead of the mouse position.
- `DisplayNBTScreen` and `DebugRenderOverlay` text was invisible (white with zero alpha).
- `WorldUtils.getBlockEntitiesInSphere` returned the center block entity for every position.
- `AttributeHelper` never found the entity's attribute, did not re-add a changed modifier, and threw when the same
  modifier was applied twice.
- `ExtendedShapedRecipeBuilder.Basic(items, category, result, count, Factory)` ignored `count`.
- `EnumUtils.cycle` threw a `NullPointerException` for enum constants with bodies.
- `InventoryUtils.createPlayerSlots` placed the hotbar at x=8 instead of `startX`.
- `/sl_tp` teleported players twice.
- `DataResourceManager.getKey` returned the wrong key when two files decoded to equal values.

## [26.3-13.0.0] - 2026-11-26
- Ported to Minecraft 26.3 and NeoForge 26.3
### Changed
- **Breaking:** `LibRecipeProvider` now takes the recipe and advancement `BootstrapContext`s (recipes are a reloadable
  datapack registry in 26.3). `createRunner` is removed; register providers in `GatherDataRegistryEntriesEvent` with
  `event.recipe(...)` or `LibRecipeProvider.createBootstrap(...)`.
- **Breaking:** `LibWorldGenProvider` now takes only a mod ID. Call `gather(event)` from
  `GatherDataRegistryEntriesEvent` in place of `createRunner()`. `ConfiguredFeature` usages are replaced by `Feature`
  (`registerConfiguredFeatures` -> `registerFeatures`, `configuredFeatureKey` -> `featureKey`).
- `DimensionFilterPlacement` updated for the new `PlacementModifier` interface; its registry entry is now the
  `MapCodec` itself.
- `InputUtils` now delegates to vanilla's modifier key checks (GLFW was replaced by SDL).

## [26.2-12.0.0] - 2026-10-18
### Changed
- Ported to Minecraft 26.2 and NeoForge 26.2 (Acidglow) [#48]
- Updated recipe, data-generation, world, client-screen, and registry integrations for the 26.2 API.

### Fixed
- Restored the `IngredientWithCount` empty sentinel after vanilla 26.2 disallowed empty vanilla ingredients.
- Corrected Mixbox blending alpha handling and empty-input behavior.

## [26.1-11.2.0] - 2026-04-16
### Added
- A new color blending algorithm plus color blending helper methods

## [26.1-11.1.4] - 2026-03-27
- Updated `ExtendedShapedRecipeBuilder` and `ExtendedShapelessRecipeBuilder` to match new recipe changes

## [26.1-11.1.3] - 2026-03-26
- Corrected `ExtendedShapedRecipe` and `ExtendedShapelessRecipe` to allow proper serializer to be returned

## [26.1-11.1.2] - 2026-03-25
- Port to Minecraft 26.1 (NeoForge)
- `ExtendedShapedRecipe` and `ExtendedShapelessRecipe` now extend the vanilla classes and have been mostly gutted. But
they contain helper methods to create basic serializers.

## [1.21.11-11.1.1] - 2026-03-01
- Add `crop_cutout` model template for data generation

## [1.21.11-11.1.0] - 2026-02-25
- Add `LibBlockModelGenerators` and `cross_cutout` model templates
- Fixed an issue with `LibRecipeProvider#smeltingAndBlastingRecipes` not handling tags correctly
- Small refactoring in `InitialSpawnItems`: deprecate `add` and add `addItem` and `addItems`

## [1.21.11-11.0.4] - 2026-01-16
- Add `LibBlockItemTagsProvider`

## [1.21.11-11.0.3] - 2026-01-04
- Ported to Minecraft 1.21.11 (NeoForge)

## [1.21.10-11.0.3] - 2025-10-18
- Ported to Minecraft 1.21.10 (NeoForge)

## [1.21.7-11.0.0] - 2025-07-04
- Ported to Minecraft 1.21.7 (NeoForge)

## [1.21.5-11.0.0] - 2025-05-27
- Ported to Minecraft 1.21.5 (NeoForge)
- Added LibModelProvider and LibWorldGenProvider (WIP)

## [1.21.1-10.5.1] - 2025-05-25
- Add DimPos#getPosLevel

## [1.21.1-10.5.0] - 2025-05-24
- Refactored DimPos and TeleportUtils
- Add CODEC and STREAM_CODEC to DimPos
- Deprecated DimensionId

## [1.21.1-10.4.0] - 2025-03-09
- Built against latest 1.21.1 NeoForge version, no significant changes

## [1.21-10.3.1] - 2024-12-31
- Fixed loot table location tooltip for `LootContainerItem`s

## [1.21-10.3.0] - 2024-09-16
- Added methods to ExtendedShapedRecipeBuilder and ExtendedShapelessRecipeBuilder that accepts ICustomIngredients

## [1.21-10.2.0] - 2024-08-04
- Added equals and hashCode to Color, so it can be used as a DataComponent
- Added StackList.from(CraftingInput)

## [1.21-10.1.0] - 2024-07-13
- Added stream codec for Color

## [1.21-10.0.0] - 2024-06-23
- Updated for Minecraft 1.21 (NeoForge)
- Removed Lazy and EnchantmentWithLevel (pending investigation of enchantment changes)

## [1.20.6-9.2.0] - 2024-06-21
- Updated for Minecraft 1.20.6 (NeoForge)
- Removed: sl_nbt command
- Removed: BlockUtils, NBTSerializer, TriConsumer, TriFunction
- Various renames and refactoring

## [9.1.2] - 2024-06-16
- Assorted internal changes and fixes

## [9.0.0] - 2024-03-31
- Updated for NeoForge and Minecraft 1.20.4

## [8.0.0] - 2023-06-13
- Updated for Minecraft 1.20.1 (Cyborgmas) [#41]

## [7.2.0] - 2023-05-16
- Updated for Minecraft 1.19.4

## [7.1.0] - 2023-03-11
- Updated for Minecraft 1.19.3
- Changed extended recipe builder method names to match vanilla ones and added RecipeCategory parameters everywhere

## [7.0.3] - 2022-09-04
- Added some additional methods to `NameUtils`

## [7.0.2] - 2022-08-30
- Bump to Forge 43.1.3 (Minecraft 1.19.2) (No code changes, should be compatible with 1.19)

## [7.0.1] - 2022-08-15
- Updated to Forge 41.1.0 (Minecraft 1.19)

## [7.0.0] - 2022-07-10
- Updated to 1.19
