package com.ultramega.stepcrafter.common.support.patternresource;

import com.ultramega.stepcrafter.common.support.MinecraftTestSetup;
import com.ultramega.stepcrafter.common.support.ResourceMinMaxAmount;
import com.ultramega.stepcrafter.common.support.ResourceStatus;

import com.refinedmods.refinedstorage.common.support.resource.ItemResource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatternResourceContainerImplTest {
    private static final ResourceMinMaxAmount PAPER_AMOUNTS = new ResourceMinMaxAmount(new ItemResource(Items.PAPER), 10, 200, 50, ResourceStatus.CRAFTING);

    private static final RegistryAccess REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    private PatternResourceContainerImpl container;

    @BeforeAll
    static void bootstrap() {
        MinecraftTestSetup.initialize();
    }

    @BeforeEach
    void setUp() {
        this.container = createContainer(false);
    }

    @Test
    void keepsTheAmountsWhenTheSamePatternIsSetAgain() {
        this.container.set(0, PAPER_AMOUNTS);
        this.container.setItem(0, new ItemStack(Items.PAPER));

        assertEquals(PAPER_AMOUNTS, this.container.get(0));
    }

    @Test
    void resetsTheAmountsWhenThePatternIsSwapped() {
        this.container.setItem(0, new ItemStack(Items.PAPER));
        this.container.set(0, PAPER_AMOUNTS);

        this.container.setItem(0, new ItemStack(Items.MAP));

        assertEquals(new ResourceMinMaxAmount(new ItemResource(Items.MAP), 0, 0, 1, ResourceStatus.FINISHED), this.container.get(0));
    }

    @Test
    void clearsTheAmountsWhenThePatternIsRemoved() {
        this.container.setItem(0, new ItemStack(Items.PAPER));
        this.container.set(0, PAPER_AMOUNTS);

        this.container.setItem(0, ItemStack.EMPTY);

        assertNull(this.container.get(0));
    }

    @Test
    void clearsTheAmountsWhenTheContentIsCleared() {
        this.container.setItem(0, new ItemStack(Items.PAPER));
        this.container.set(0, PAPER_AMOUNTS);
        final List<Integer> changes = new ArrayList<>();
        this.container.setChangedListener(changes::add);

        this.container.clearContent();

        assertTrue(this.container.isEmpty());
        assertNull(this.container.get(0));
        assertEquals(List.of(0), changes);
    }

    @Test
    void notifiesOncePerActualChange() {
        final List<Integer> changes = new ArrayList<>();
        this.container.setChangedListener(changes::add);

        this.container.setItem(3, new ItemStack(Items.PAPER));
        this.container.setAmounts(3, 10, 200, 50);
        this.container.setAmounts(3, 10, 200, 50);
        this.container.setItem(3, ItemStack.EMPTY);

        assertEquals(List.of(3, 3, 3), changes);
    }

    @Test
    void raisesTheMaxAmountToTheMinAmount() {
        this.container.setItem(0, new ItemStack(Items.PAPER));
        this.container.setAmounts(0, 100, 10, 1);
        this.container.setDefaultAmounts(64, 0, 1);
        this.container.setItem(1, new ItemStack(Items.MAP));

        assertEquals(new ResourceMinMaxAmount(new ItemResource(Items.PAPER), 100, 100, 1, ResourceStatus.FINISHED), this.container.get(0));
        assertEquals(new ResourceMinMaxAmount(new ItemResource(Items.MAP), 64, 64, 1, ResourceStatus.FINISHED), this.container.get(1));
    }

    @Test
    void doesNotAcceptNegativeAmounts() {
        this.container.setItem(0, new ItemStack(Items.PAPER));
        this.container.setAmounts(0, -1, -1, -1);

        assertEquals(new ResourceMinMaxAmount(new ItemResource(Items.PAPER), 0, 0, 0, ResourceStatus.FINISHED), this.container.get(0));
    }

    @Test
    void continuesUntilTheMaxAmountAfterAnInterruption() {
        for (final ResourceStatus status : ResourceStatus.values()) {
            final ResourceMinMaxAmount amounts = PAPER_AMOUNTS.toBuilder().status(status).build();

            assertFalse(amounts.isSatisfied(9));
            assertEquals(status == ResourceStatus.FINISHED, amounts.isSatisfied(10));
            assertEquals(status == ResourceStatus.FINISHED, amounts.isSatisfied(199));
            assertTrue(amounts.isSatisfied(200));
        }
    }

    @Test
    void clearsTheAmountsWhenThePatternIsTakenOutWithoutSettingTheSlot() {
        this.container.setItem(0, new ItemStack(Items.PAPER));
        this.container.set(0, PAPER_AMOUNTS);

        this.container.removeItem(0, 1);

        assertNull(this.container.get(0));
    }

    @Test
    void restoresTheSavedAmountsWithoutNotifyingPerSlot() {
        final List<Integer> changes = new ArrayList<>();
        this.container.setChangedListener(changes::add);

        this.container.fromTag(savedTag(Map.of(0, new ItemStack(Items.PAPER)), Map.of(0, PAPER_AMOUNTS)), REGISTRIES);

        assertTrue(this.container.getItem(0).is(Items.PAPER));
        assertEquals(PAPER_AMOUNTS, this.container.get(0));
        assertTrue(changes.isEmpty());
    }

    @Test
    void repairsSavedAmountsThatDoNotMatchTheItems() {
        this.container.fromTag(savedTag(
            Map.of(1, new ItemStack(Items.PAPER), 2, new ItemStack(Items.MAP)),
            Map.of(0, PAPER_AMOUNTS, 2, PAPER_AMOUNTS)
        ), REGISTRIES);

        assertNull(this.container.get(0));
        assertEquals(new ResourceMinMaxAmount(new ItemResource(Items.PAPER), 0, 0, 1, ResourceStatus.FINISHED), this.container.get(1));
        assertEquals(PAPER_AMOUNTS.toBuilder().resource(new ItemResource(Items.MAP)).build(), this.container.get(2));
    }

    @Test
    void restoresFiltersWithoutItems() {
        final PatternResourceContainerImpl filter = createContainer(true);

        filter.fromTag(savedTag(Map.of(), Map.of(4, PAPER_AMOUNTS)), REGISTRIES);

        assertEquals(PAPER_AMOUNTS, filter.get(4));
    }

    private static PatternResourceContainerImpl createContainer(final boolean isFilter) {
        return new PatternResourceContainerImpl(9, () -> null, null, null, isFilter, () -> 0);
    }

    private static ListTag savedTag(final Map<Integer, ItemStack> items, final Map<Integer, ResourceMinMaxAmount> amounts) {
        final PatternResourceContainerImpl itemContainer = createContainer(false);
        items.forEach(itemContainer::setItem);
        final PatternResourceContainerImpl amountContainer = createContainer(true);
        amounts.forEach(amountContainer::set);

        final ListTag tag = new ListTag();
        tag.add(itemContainer.createTag(REGISTRIES).getCompound(0));
        tag.add(amountContainer.createTag(REGISTRIES).getCompound(1));
        return tag;
    }
}
