package com.talhanation.recruits.network;

import com.talhanation.recruits.Main;
import com.talhanation.recruits.entities.AbstractLeaderEntity;
import de.maxhenkel.corelib.net.Message;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.Objects;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
public class MessagePatrolLeaderRemoveWayPoint implements Message<MessagePatrolLeaderRemoveWayPoint> {
    private UUID worker;

    public MessagePatrolLeaderRemoveWayPoint() {
    }

    public MessagePatrolLeaderRemoveWayPoint(UUID recruit) {
        this.worker = recruit;
    }

    public Dist getExecutingSide() {
        return Dist.DEDICATED_SERVER;
    }
	@Override
    public void executeServerSide(NetworkEvent.Context context) {
        ServerPlayer player = Objects.requireNonNull(context.getSender());
        context.enqueueWork(() -> findLeaderInLevel(player, this.worker)
                .ifPresent(leader -> removeLastWayPoint(player, leader)));
    }

	private static Optional<AbstractLeaderEntity> findLeaderInLevel(ServerPlayer player, UUID leaderUUID) {
		if (!(player.level() instanceof ServerLevel serverLevel)) return Optional.empty();
		Entity entity = serverLevel.getEntity(leaderUUID);
		if (entity instanceof AbstractLeaderEntity leader && leader.isAlive()) {
			return Optional.of(leader);
		}
		return Optional.empty();
	}

	private void removeLastWayPoint(ServerPlayer player, AbstractLeaderEntity leaderEntity) {
        if (!leaderEntity.WAYPOINTS.isEmpty()) leaderEntity.WAYPOINTS.pop();
        if (!leaderEntity.WAYPOINT_ITEMS.isEmpty()) leaderEntity.WAYPOINT_ITEMS.pop();

        if (leaderEntity.WAYPOINTS.isEmpty()) {
            leaderEntity.setWaypointIndex(0);
            leaderEntity.currentWaypoint = null;
        } else if (leaderEntity.getWaypointIndex() >= leaderEntity.WAYPOINTS.size()) {
            int clampedIndex = leaderEntity.WAYPOINTS.size() - 1;
            leaderEntity.setWaypointIndex(clampedIndex);
            leaderEntity.currentWaypoint = leaderEntity.WAYPOINTS.get(clampedIndex);
        }

        Main.SIMPLE_CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new MessageToClientUpdateLeaderScreen(leaderEntity.WAYPOINTS, leaderEntity.WAYPOINT_ITEMS, leaderEntity.getArmySize()));
    }

    public MessagePatrolLeaderRemoveWayPoint fromBytes(FriendlyByteBuf buf) {
        this.worker = buf.readUUID();
        return this;
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUUID(this.worker);
    }
}
