package com.talhanation.recruits.entities.ai;

import com.talhanation.recruits.entities.AbstractRecruitEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;

public class RecruitMoveToPosGoal extends Goal {
    private final AbstractRecruitEntity recruit;
    private final double speedModifier;
    private int timeToRecalcPath;

    public RecruitMoveToPosGoal(AbstractRecruitEntity recruit, double v) {
        this.recruit = recruit;
        this.speedModifier = v;
    }

    @Override
    public void start() {
        super.start();
        this.timeToRecalcPath = 0;
    }

    public boolean canUse() {
        return recruit.getShouldMovePos() && !recruit.needsToGetFood() && !recruit.getShouldMount();
    }

    public boolean canContinueToUse() {
        return this.canUse();
    }

	@Override
	public void stop() {
		super.stop();
		this.recruit.getNavigation().stop();
	}
	@Override
	public void tick() {
		BlockPos blockpos = this.recruit.getMovePos();
		if (blockpos != null) {
			if (--this.timeToRecalcPath <= 0) {
				this.timeToRecalcPath = this.recruit.getVehicle() != null ? this.adjustedTickDelay(5) : this.adjustedTickDelay(10);

				double targetX = blockpos.getX() + 0.5D;
				double targetZ = blockpos.getZ() + 0.5D;
				double targetY = blockpos.getY();

				double dx = recruit.getX() - targetX;
				double dz = recruit.getZ() - targetZ;
				double horizontalDistance = dx * dx + dz * dz;

				double stopDistSqr = 2.25D;
				if (this.recruit.getVehicle() != null) {
					float width = this.recruit.getVehicle().getBbWidth();
					stopDistSqr = Math.max(stopDistSqr, (width * 1.5D) * (width * 1.5D));
				}

				if (horizontalDistance >= stopDistSqr) {
					this.recruit.getNavigation().moveTo(targetX, targetY, targetZ, this.speedModifier);
					if (recruit.horizontalCollision || recruit.minorHorizontalCollision) {
						this.recruit.getJumpControl().jump();
					}
				} else {
					recruit.getNavigation().stop();
					recruit.setShouldMovePos(false);
					recruit.clearMovePos();
					recruit.reachedMovePos = true;
				}
			}
		}
	}
}