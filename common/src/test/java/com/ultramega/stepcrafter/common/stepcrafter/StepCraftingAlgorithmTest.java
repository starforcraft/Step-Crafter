package com.ultramega.stepcrafter.common.stepcrafter;

import com.ultramega.stepcrafter.common.PlatformProxy;
import com.ultramega.stepcrafter.common.stepcrafter.status.StepTaskStatus;
import com.ultramega.stepcrafter.common.support.MinecraftTestSetup;

import com.refinedmods.refinedstorage.api.autocrafting.Ingredient;
import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.PatternLayout;
import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;
import com.refinedmods.refinedstorage.api.storage.StorageImpl;
import com.refinedmods.refinedstorage.common.api.support.resource.FluidOperationResult;
import com.refinedmods.refinedstorage.common.support.network.component.PlatformStorageNetworkComponent;
import com.refinedmods.refinedstorage.common.support.resource.FluidResource;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StepCraftingAlgorithmTest {
    private static final long BUCKET_AMOUNT = 1000;

    @BeforeAll
    static void setUp() {
        MinecraftTestSetup.initialize();

        PlatformProxy.loadPlatform(new PlatformProxy() {
            @Override
            public ItemStack getCraftingRemainingItem(final ItemStack itemStack) {
                return itemStack.is(Items.WATER_BUCKET) ? new ItemStack(Items.BUCKET) : ItemStack.EMPTY;
            }
        });
        com.refinedmods.refinedstorage.common.PlatformProxy.loadPlatform(
            new com.refinedmods.refinedstorage.common.PlatformProxy() {
                @Override
                public long getBucketAmount() {
                    return BUCKET_AMOUNT;
                }

                @Override
                public Optional<FluidOperationResult> drainContainer(final ItemStack container) {
                    return container.is(Items.WATER_BUCKET)
                        ? Optional.of(new FluidOperationResult(new ItemStack(Items.BUCKET), new FluidResource(Fluids.WATER), BUCKET_AMOUNT))
                        : Optional.empty();
                }
            }
        );
    }

    @Test
    void rejectsOtherPotionsWhenTheExactPotionIsMissing() {
        final ItemResource healing = ItemResource.ofItemStack(PotionContents.createItemStack(Items.POTION, Potions.HEALING));
        final ItemResource swiftness = ItemResource.ofItemStack(PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        final PlatformStorageNetworkComponent storage = storageWith(new ResourceAmount(swiftness, 2));
        final Map<ResourceKey, StepTaskStatus.ItemType> status = new HashMap<>();

        assertTrue(storage.getFuzzy(healing).contains(swiftness));
        assertNull(StepCraftingAlgorithm.prepareCraft(storage, craftingPattern(new Ingredient(1, List.of(healing))), status, Actor.EMPTY));
        assertEquals(StepTaskStatus.ItemType.MISSING, status.get(healing));
        assertEquals(2, storage.get(swiftness));
    }

    @Test
    void extractsOnlyTheExactPotionWhenBothVariantsAreStored() {
        final ItemResource healing = ItemResource.ofItemStack(PotionContents.createItemStack(Items.POTION, Potions.HEALING));
        final ItemResource swiftness = ItemResource.ofItemStack(PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
        final PlatformStorageNetworkComponent storage = storageWith(new ResourceAmount(healing, 1), new ResourceAmount(swiftness, 2));
        final Map<ResourceKey, StepTaskStatus.ItemType> status = new HashMap<>();

        final var preparation = StepCraftingAlgorithm.prepareCraft(
            storage, craftingPattern(new Ingredient(1, List.of(healing))), status, Actor.EMPTY
        );
        assertNotNull(preparation);
        assertEquals(StepTaskStatus.ItemType.NORMAL, status.get(healing));
        StepCraftingAlgorithm.extractResolvedInputs(storage, preparation.resolvedInputs(), null, Actor.EMPTY);

        assertEquals(0, storage.get(healing));
        assertEquals(2, storage.get(swiftness));
    }

    @Test
    void acceptsAlternativesListedByAFuzzyCraftingPattern() {
        final ItemResource oak = new ItemResource(Items.OAK_PLANKS);
        final ItemResource birch = new ItemResource(Items.BIRCH_PLANKS);
        final ItemResource namedBirch = new ItemResource(Items.BIRCH_PLANKS, DataComponentPatch.builder()
            .set(DataComponents.CUSTOM_NAME, Component.literal("Reserved"))
            .build());
        final PlatformStorageNetworkComponent storage = storageWith(new ResourceAmount(birch, 1), new ResourceAmount(namedBirch, 1));
        final Pattern pattern = craftingPattern(new Ingredient(1, List.of(oak, birch)));

        final var preparation = StepCraftingAlgorithm.prepareCraft(storage, pattern, null, Actor.EMPTY);
        assertNotNull(preparation);
        StepCraftingAlgorithm.extractResolvedInputs(storage, preparation.resolvedInputs(), null, Actor.EMPTY);

        assertEquals(0, storage.get(birch));
        assertEquals(1, storage.get(namedBirch));
        assertNull(StepCraftingAlgorithm.prepareCraft(storage, pattern, null, Actor.EMPTY));
    }

    @Test
    void acceptsAlternativesListedByAProcessingPattern() {
        final ItemResource oak = new ItemResource(Items.OAK_PLANKS);
        final ItemResource birch = new ItemResource(Items.BIRCH_PLANKS);
        final PlatformStorageNetworkComponent storage = storageWith(new ResourceAmount(birch, 1));
        final Pattern pattern = new Pattern(UUID.randomUUID(), PatternLayout.external(
            List.of(new Ingredient(1, List.of(oak, birch))), outputs()
        ));

        final var preparation = StepCraftingAlgorithm.prepareCraft(storage, pattern, null, Actor.EMPTY);
        assertNotNull(preparation);
        StepCraftingAlgorithm.extractResolvedInputs(storage, preparation.resolvedInputs(), null, Actor.EMPTY);

        assertEquals(0, storage.get(birch));
    }

    @Test
    void combinesExactStoredFluidWithFilledBuckets() {
        final FluidResource water = new FluidResource(Fluids.WATER);
        final FluidResource namedWater = new FluidResource(Fluids.WATER, DataComponentPatch.builder()
            .set(DataComponents.CUSTOM_NAME, Component.literal("Reserved"))
            .build());
        final ItemResource waterBucket = new ItemResource(Items.WATER_BUCKET);
        final PlatformStorageNetworkComponent storage = storageWith(
            new ResourceAmount(water, BUCKET_AMOUNT),
            new ResourceAmount(namedWater, 2 * BUCKET_AMOUNT),
            new ResourceAmount(waterBucket, 1)
        );
        final Pattern pattern = craftingPattern(new Ingredient(2 * BUCKET_AMOUNT, List.of(water)));

        final var preparation = StepCraftingAlgorithm.prepareCraft(storage, pattern, null, Actor.EMPTY);
        assertNotNull(preparation);
        assertTrue(preparation.totalResources().contains(new ResourceAmount(new ItemResource(Items.BUCKET), 1)));
        StepCraftingAlgorithm.extractResolvedInputs(storage, preparation.resolvedInputs(), null, Actor.EMPTY);

        assertEquals(0, storage.get(water));
        assertEquals(0, storage.get(waterBucket));
        assertEquals(2 * BUCKET_AMOUNT, storage.get(namedWater));
        assertNull(StepCraftingAlgorithm.prepareCraft(storage, pattern, null, Actor.EMPTY));
    }

    private static Pattern craftingPattern(final Ingredient ingredient) {
        return new Pattern(UUID.randomUUID(), PatternLayout.internal(List.of(ingredient), outputs(), List.of()));
    }

    private static List<ResourceAmount> outputs() {
        return List.of(new ResourceAmount(new ItemResource(Items.STICK), 1));
    }

    private static PlatformStorageNetworkComponent storageWith(final ResourceAmount... amounts) {
        final PlatformStorageNetworkComponent storage = new PlatformStorageNetworkComponent();
        storage.addSource(new StorageImpl());
        for (final ResourceAmount amount : amounts) {
            storage.insert(amount.resource(), amount.amount(), Action.EXECUTE, Actor.EMPTY);
        }
        return storage;
    }
}
