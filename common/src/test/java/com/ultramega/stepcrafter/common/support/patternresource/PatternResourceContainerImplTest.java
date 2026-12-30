package com.ultramega.stepcrafter.common.support.patternresource;

import com.ultramega.stepcrafter.common.support.MinecraftTestSetup;
import com.ultramega.stepcrafter.common.support.ResourceMinMaxAmount;
import com.ultramega.stepcrafter.common.support.ResourceStatus;

import com.refinedmods.refinedstorage.common.support.resource.ItemResource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

    private PatternResourceContainerImpl container;

    @BeforeAll
    static void bootstrap() {
        MinecraftTestSetup.initialize();
    }

    @BeforeEach
    void setUp() {
        this.container = new PatternResourceContainerImpl(9, () -> null, null, null, false, () -> 0);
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
    void restoresTheSavedAmounts() {
        this.container.getItems().set(0, new ItemStack(Items.PAPER));

        this.container.load(new PatternResourceContainerContents(List.of(Optional.of(PAPER_AMOUNTS))));

        assertEquals(PAPER_AMOUNTS, this.container.get(0));
    }

    @Test
    void repairsSavedAmountsThatDoNotMatchTheItems() {
        this.container.getItems().set(1, new ItemStack(Items.PAPER));
        this.container.getItems().set(2, new ItemStack(Items.MAP));

        this.container.load(new PatternResourceContainerContents(
            List.of(Optional.of(PAPER_AMOUNTS), Optional.empty(), Optional.of(PAPER_AMOUNTS))
        ));

        assertNull(this.container.get(0));
        assertEquals(new ResourceMinMaxAmount(new ItemResource(Items.PAPER), 0, 0, 1, ResourceStatus.FINISHED), this.container.get(1));
        assertEquals(PAPER_AMOUNTS.toBuilder().resource(new ItemResource(Items.MAP)).build(), this.container.get(2));
    }
}
