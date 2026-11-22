package net.silentchaos512.lib.data.worldgen;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SimpleBlockFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.data.event.DatapackRegistryGatherer;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Aids in generating world generation data files. Create an instance of your subclass, then call
 * {@link #gather(DatapackRegistryGatherer)} from your {@code GatherDataRegistryEntriesEvent} handler:
 * <pre>{@code new MyWorldGenProvider(MOD_ID).gather(event);}</pre>
 *
 * @since 11.0.0 (reworked for the 26.3 registry data generation in 13.0.0)
 */
public abstract class LibWorldGenProvider {
    public static final RuleTest REPLACE_STONE = new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES);
    public static final RuleTest REPLACE_DEEPSLATE = new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
    public static final RuleTest REPLACE_NETHERRACK = new TagMatchTest(Tags.BlockItems.NETHERRACKS.block());
    public static final RuleTest REPLACE_END_STONE = new TagMatchTest(Tags.BlockItems.END_STONES.block());

    protected final String modId;

    public LibWorldGenProvider(String modId) {
        this.modId = modId;
    }

    /**
     * Adds this provider's features, placed features, and biome modifiers to the gatherer.
     *
     * @param gatherer Usually the {@code GatherDataRegistryEntriesEvent}
     * @return The gatherer, for chaining
     * @since 13.0.0
     */
    public DatapackRegistryGatherer gather(DatapackRegistryGatherer gatherer) {
        return gatherer
                .add(Registries.FEATURE, this::registerFeatures)
                .add(Registries.PLACED_FEATURE, this::registerPlacedFeatures)
                .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, this::registerBiomeModifiers);
    }

    public abstract void registerFeatures(BootstrapContext<Feature> ctx);

    public abstract void registerPlacedFeatures(BootstrapContext<PlacedFeature> ctx);

    public abstract void registerBiomeModifiers(BootstrapContext<BiomeModifier> ctx);

    //region registration helpers

    protected void register(BootstrapContext<Feature> ctx, Identifier key, Feature feature) {
        ctx.register(featureKey(key), feature);
    }

    protected void register(BootstrapContext<PlacedFeature> ctx, Identifier key, Function<Holder<Feature>, PlacedFeature> placedFeature) {
        ctx.register(placedFeatureKey(key), placedFeature.apply(holderFeature(ctx, featureKey(key))));
    }

    protected void register(BootstrapContext<PlacedFeature> ctx, Identifier key, PlacedFeature placedFeature) {
        ctx.register(placedFeatureKey(key), placedFeature);
    }

    protected void registerBiomeAddFeature(
            BootstrapContext<BiomeModifier> ctx,
            Identifier key,
            TagKey<Biome> biomes,
            GenerationStep.Decoration decorationStep,
            List<Identifier> placedFeatureKeys
    ) {
        ctx.register(
                biomeModifierKey(key),
                new BiomeModifiers.AddFeaturesBiomeModifier(
                        ctx.lookup(Registries.BIOME).getOrThrow(biomes),
                        HolderSet.direct(
                                placedFeatureKeys.stream()
                                        .map(placedFeatureKey -> holderPlaced(ctx, placedFeatureKey))
                                        .toList()
                        ),
                        decorationStep
                )
        );
    }

    //endregion

    //region ResourceKey helpers

    public static ResourceKey<Feature> featureKey(Identifier name) {
        return ResourceKey.create(Registries.FEATURE, name);
    }

    public static ResourceKey<PlacedFeature> placedFeatureKey(Identifier name) {
        return ResourceKey.create(Registries.PLACED_FEATURE, name);
    }

    public static ResourceKey<BiomeModifier> biomeModifierKey(Identifier name) {
        return ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, name);
    }

    //endregion

    //region Holder helpers

    public static Holder<Feature> holderFeature(BootstrapContext<PlacedFeature> ctx, ResourceKey<Feature> location) {
        return ctx.lookup(Registries.FEATURE).getOrThrow(location);
    }

    public static Holder<PlacedFeature> holderPlaced(BootstrapContext<BiomeModifier> ctx, Identifier location) {
        return ctx.lookup(Registries.PLACED_FEATURE).getOrThrow(placedFeatureKey(location));
    }

    //endregion

    //region Feature helpers

    public static Feature simpleBlockFeature(Supplier<? extends Block> block) {
        return new SimpleBlockFeature(BlockStateProvider.of(block.get()));
    }

    //endregion

    //region PlacedFeature helpers

    public static PlacedFeature placeOnSurfaceWithRarity(Holder<Feature> feature, int rarityOnceEvery) {
        if (rarityOnceEvery < 1) {
            throw new IllegalArgumentException("rarity must be greater than zero");
        }
        return new PlacedFeature(feature, List.of(
                RarityFilter.onAverageOnceEvery(rarityOnceEvery),
                InSquarePlacement.spread(),
                PlacementUtils.HEIGHTMAP_WORLD_SURFACE,
                BiomeFilter.biome()
        ));
    }

    //endregion
}
