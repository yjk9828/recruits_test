package com.talhanation.recruits.network;

import com.talhanation.recruits.entities.AbstractLeaderEntity;
import de.maxhenkel.corelib.net.Message;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.Objects;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
public class MessagePatrolLeaderSetPatrolState implements Message<MessagePatrolLeaderSetPatrolState> {
    private UUID recruit;
    private byte state;

    public MessagePatrolLeaderSetPatrolState() {
    }

    public MessagePatrolLeaderSetPatrolState(UUID recruit, byte state) {
        this.recruit = recruit;
        this.state = state;
    }

    public Dist getExecutingSide() {
        return Dist.DEDICATED_SERVER;
    }
	@Override
    public void executeServerSide(NetworkEvent.Context context) {
        ServerPlayer player = Objects.requireNonNull(context.getSender());
        context.enqueueWork(() -> findLeaderInLevel(player, this.recruit)
                .ifPresent(this::setState));
    }

	private static Optional<AbstractLeaderEntity> findLeaderInLevel(ServerPlayer player, UUID leaderUUID) {
		if (!(player.level() instanceof ServerLevel serverLevel)) return Optional.empty();
		Entity entity = serverLevel.getEntity(leaderUUID);
		if (entity instanceof AbstractLeaderEntity leader && leader.isAlive()) {
			return Optional.of(leader);
		}
		return Optional.empty();
	}

	public void setState(AbstractLeaderEntity leader) {
        AbstractLeaderEntity.State leaderState = AbstractLeaderEntity.State.fromIndex(state);
        switch (leaderState) {
            case PATROLLING -> {
                leader.setFollowState(0);
                if (leader.army != null) {
                    for (AbstractRecruitEntity unit : leader.army.getAllRecruitUnits()) {
                        if (unit.getUUID().equals(leader.getUUID())) continue;
                        unit.setShouldProtect(false);
                    }
                }
            }
            case STOPPED, PAUSED -> {
                leader.setFollowState(1);
                if (leader.army != null) {
                    for (AbstractRecruitEntity unit : leader.army.getAllRecruitUnits()) {
                        if (unit.getUUID().equals(leader.getUUID())) continue;
                        unit.clearHoldPos();
                        unit.setShouldMovePos(false);
                        unit.setProtectUUID(java.util.Optional.of(leader.getUUID()));
                        unit.setShouldProtect(true);
                        unit.setFollowState(5);
                    }
                }
            }
        }
        leader.setPatrolState(leaderState);
        leader.currentWaypoint = null;
    }

    public MessagePatrolLeaderSetPatrolState fromBytes(FriendlyByteBuf buf) {
        this.recruit = buf.readUUID();
        this.state = buf.readByte();
        return this;
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUUID(this.recruit);
        buf.writeByte(this.state);
    }
}