package com.ultramega.stepcrafter.common.network.stepcrafter;

import com.ultramega.stepcrafter.common.stepcrafter.StepCrafterNetworkNode;
import com.ultramega.stepcrafter.common.support.MinecraftTestSetup;
import com.ultramega.stepcrafter.common.support.PatternMinMax;
import com.ultramega.stepcrafter.common.support.ResourceMinMaxAmount;
import com.ultramega.stepcrafter.common.support.ResourceStatus;

import com.refinedmods.refinedstorage.api.autocrafting.Ingredient;
import com.refinedmods.refinedstorage.api.autocrafting.Pattern;
import com.refinedmods.refinedstorage.api.autocrafting.PatternLayout;
import com.refinedmods.refinedstorage.api.autocrafting.calculation.CancellationToken;
import com.refinedmods.refinedstorage.api.autocrafting.task.TaskId;
import com.refinedmods.refinedstorage.api.resource.ResourceAmount;
import com.refinedmods.refinedstorage.api.resource.ResourceKey;
import com.refinedmods.refinedstorage.api.storage.Actor;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StepCraftingNetworkComponentImplTest {
    private static final Pattern PLANKS = new Pattern(UUID.randomUUID(), PatternLayout.internal(
        List.of(new Ingredient(1, List.of(Resource.LOG))), List.of(new ResourceAmount(Resource.PLANKS, 4)), List.of()
    ));

    private StepCraftingNetworkComponentImpl network;

    @BeforeAll
    static void bootstrap() {
        MinecraftTestSetup.initialize();
    }

    @BeforeEach
    void setUp() {
        this.network = new StepCraftingNetworkComponentImpl();
    }

    @Test
    void removesTheOutputWhenThePatternIsTakenOutRegardlessOfBatchSize() {
        final StepCrafterNetworkNode node = this.activeNode();
        node.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 50));
        assertEquals(Set.of(output(10, 200)), this.network.getOutputs());

        node.tryUpdatePattern(0, null);

        assertTrue(this.network.getOutputs().isEmpty());
        assertTrue(this.startTask().isEmpty());
    }

    @Test
    void replacesTheOutputWhenTheAmountsChange() {
        final StepCrafterNetworkNode node = this.activeNode();
        node.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 50));
        node.tryUpdatePattern(0, new PatternMinMax(PLANKS, 0, 0, 1));

        assertEquals(Set.of(output(0, 0)), this.network.getOutputs());
    }

    @Test
    void keepsPatternsWithoutAmountsStepCraftable() {
        final StepCrafterNetworkNode node = this.activeNode();
        node.tryUpdatePattern(0, new PatternMinMax(PLANKS, 0, 0, 1));

        assertEquals(Set.of(output(0, 0)), this.network.getOutputs());
        assertTrue(this.startTask().isPresent());
    }

    @Test
    void removesTheOutputsWhenTheStepCrafterLeavesTheNetwork() {
        final StepCrafterNetworkNode node = this.activeNode();
        node.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 50));

        node.onRemovedFromContainer(this.network);

        assertTrue(this.network.getOutputs().isEmpty());
        assertTrue(this.startTask().isEmpty());
    }

    @Test
    void keepsTheOutputWhileAnotherStepCrafterHasTheSamePattern() {
        final StepCrafterNetworkNode first = this.activeNode();
        final StepCrafterNetworkNode second = this.activeNode();
        first.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 1));
        second.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 1));

        second.tryUpdatePattern(0, null);

        assertEquals(Set.of(output(10, 200)), this.network.getOutputs());
        assertTrue(this.startTask().isPresent());
        assertEquals(1, first.getTasks().size());
    }

    @Test
    void keepsTheOutputWhileAnotherSlotHasTheSamePattern() {
        final StepCrafterNetworkNode node = this.activeNode();
        node.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 1));
        node.tryUpdatePattern(1, new PatternMinMax(PLANKS, 10, 200, 1));

        node.tryUpdatePattern(0, null);

        assertEquals(Set.of(output(10, 200)), this.network.getOutputs());
        assertTrue(this.startTask().isPresent());
    }

    @Test
    void exposesLoadedPatternsOnlyWhileActive() {
        final StepCrafterNetworkNode node = new StepCrafterNetworkNode(0, 9);
        node.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 50));
        node.onAddedIntoContainer(this.network);
        assertTrue(this.network.getOutputs().isEmpty());

        node.setActive(true);
        node.setActive(true);
        assertEquals(Set.of(output(10, 200)), this.network.getOutputs());

        node.setActive(false);
        assertTrue(this.network.getOutputs().isEmpty());
    }

    @Test
    void doesNotExposePatternsChangedWhileInactive() {
        final StepCrafterNetworkNode node = this.activeNode();
        node.setActive(false);

        node.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 1));
        assertTrue(this.network.getOutputs().isEmpty());

        node.setActive(true);
        assertEquals(Set.of(output(10, 200)), this.network.getOutputs());
    }

    @Test
    void changingThePriorityOfAnInactiveStepCrafterDoesNotSelectIt() {
        final StepCrafterNetworkNode active = this.activeNode();
        active.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 1));
        final StepCrafterNetworkNode inactive = this.activeNode();
        inactive.tryUpdatePattern(0, new PatternMinMax(PLANKS, 5, 5, 1));
        inactive.setActive(false);

        inactive.setPriority(100);

        assertTrue(this.startTask().isPresent());
        assertEquals(1, active.getTasks().size());
    }

    @Test
    void usesTheStepCrafterWithTheHighestPriority() {
        final StepCrafterNetworkNode low = this.activeNode();
        low.tryUpdatePattern(0, new PatternMinMax(PLANKS, 10, 200, 1));
        final StepCrafterNetworkNode high = this.activeNode();
        high.tryUpdatePattern(0, new PatternMinMax(PLANKS, 5, 5, 1));

        high.setPriority(100);

        assertTrue(this.startTask().isPresent());
        assertEquals(1, high.getTasks().size());
    }

    private StepCrafterNetworkNode activeNode() {
        final StepCrafterNetworkNode node = new StepCrafterNetworkNode(0, 9);
        node.setActive(true);
        node.onAddedIntoContainer(this.network);
        return node;
    }

    private Optional<TaskId> startTask() {
        return this.network.stepcrafter$startStepCraftingTask(Resource.PLANKS, 4, Actor.EMPTY, false, CancellationToken.NONE);
    }

    private static ResourceMinMaxAmount output(final long minAmount, final long maxAmount) {
        return new ResourceMinMaxAmount(Resource.PLANKS, minAmount, maxAmount, 1, ResourceStatus.FINISHED);
    }

    private enum Resource implements ResourceKey {
        LOG,
        PLANKS
    }
}
