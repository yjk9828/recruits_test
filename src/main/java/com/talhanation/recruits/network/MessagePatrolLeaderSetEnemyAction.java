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
public class MessagePatrolLeaderSetEnemyAction implements Message<MessagePatrolLeaderSetEnemyAction> {

    private UUID recruit;
    private byte action;

    public MessagePatrolLeaderSetEnemyAction() {
    }

    public MessagePatrolLeaderSetEnemyAction(UUID recruit, byte action) {
        this.recruit = recruit;
        this.action = action;
    }

    @Override
    public Dist getExecutingSide() {
        return Dist.DEDICATED_SERVER;
    }
	@Override
    public void executeServerSide(NetworkEvent.Context context) {
        ServerPlayer player = Objects.requireNonNull(context.getSender());
        context.enqueueWork(() -> findLeaderInLevel(player, this.recruit)
                .ifPresent(leader -> leader.setEnemyAction(this.action)));
    }

	private static Optional<AbstractLeaderEntity> findLeaderInLevel(ServerPlayer player, UUID leaderUUID) {
		if (!(player.level() instanceof ServerLevel serverLevel)) return Optional.empty();
		Entity entity = serverLevel.getEntity(leaderUUID);
		if (entity instanceof AbstractLeaderEntity leader && leader.isAlive()) {
			return Optional.of(leader);
		}
		return Optional.empty();
	}

    @Override
    public MessagePatrolLeaderSetEnemyAction fromBytes(FriendlyByteBuf buf) {
        this.recruit = buf.readUUID();
        this.action = buf.readByte();
        return this;
    }

    @Override
    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUUID(this.recruit);
        buf.writeByte(this.action);
    }
}