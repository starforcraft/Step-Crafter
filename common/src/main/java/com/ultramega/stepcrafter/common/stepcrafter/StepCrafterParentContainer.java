package com.ultramega.stepcrafter.common.stepcrafter;

import com.ultramega.stepcrafter.common.stepcrafter.task.StepTask;
import com.ultramega.stepcrafter.common.support.PatternMinMax;

/**
 * Makes sure that the Step Crafter is saved when its tasks change.
 */
class StepCrafterParentContainer implements StepCraftingParentContainer {
    private final StepCrafterBlockEntity blockEntity;

    StepCrafterParentContainer(final StepCrafterBlockEntity blockEntity) {
        this.blockEntity = blockEntity;
    }

    @Override
    public void add(final StepCrafterProvider provider, final PatternMinMax pattern, final int priority) {
        // no op
    }

    @Override
    public void remove(final StepCrafterProvider provider, final PatternMinMax pattern) {
        // no op
    }

    @Override
    public void update(final StepCrafterProvider provider, final PatternMinMax pattern, final int priority) {
        // no op
    }

    @Override
    public void taskAdded(final StepCrafterProvider provider, final StepTask task) {
        this.blockEntity.setChanged();
    }

    @Override
    public void taskRemoved(final StepTask task) {
        this.blockEntity.setChanged();
    }

    @Override
    public void taskCompleted(final StepTask task) {
        this.blockEntity.setChanged();
    }

    @Override
    public void taskChanged(final StepTask task) {
        this.blockEntity.setChanged();
    }
}
