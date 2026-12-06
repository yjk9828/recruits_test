package com.talhanation.recruits.network;

import com.talhanation.recruits.Main;
import com.talhanation.recruits.entities.AbstractLeaderEntity;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.entities.CaptainEntity;
import com.talhanation.recruits.entities.PatrolLeaderEntity;
import de.maxhenkel.corelib.net.Message;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
public class MessageToServerRequestGroupInspection implements Message<MessageToServerRequestGroupInspection> {

    private int groupId;

    public MessageToServerRequestGroupInspection() {
    }

    public MessageToServerRequestGroupInspection(int groupId) {
        this.groupId = groupId;
    }

    @Override
    public Dist getExecutingSide() {
        return Dist.DEDICATED_SERVER;
    }

    @Override
    public void executeServerSide(NetworkEvent.Context context) {
        ServerPlayer player = Objects.requireNonNull(context.getSender());
        context.enqueueWork(() -> {
            if (!(player.level() instanceof ServerLevel serverLevel)) return;

            int directCount = 0;
            AbstractLeaderEntity foundLeader = null;

            for (Entity entity : serverLevel.getEntities().getAll()) {
                if (!(entity instanceof AbstractRecruitEntity recruit)) continue;
                if (!recruit.isAlive()) continue;
                if (recruit.getOwnerUUID() == null || !recruit.getOwnerUUID().equals(player.getUUID())) continue;

                // 직속 그룹 기준 집계 (기존 int getId() 체계와 맞춤)
                if (recruit.getGroup() == this.groupId) {
                    directCount++;

                    if (foundLeader == null && recruit instanceof AbstractLeaderEntity leaderEntity) {
                        if (leaderEntity instanceof CaptainEntity || leaderEntity instanceof PatrolLeaderEntity) {
                            foundLeader = leaderEntity;
                        }
                    }
                }
            }

            boolean hasLeader = foundLeader != null;
            String leaderName = hasLeader ? foundLeader.getName().getString() : "";
            String leaderRole = "";
            @Nullable UUID leaderUUID = hasLeader ? foundLeader.getUUID() : null;

            if (foundLeader instanceof CaptainEntity) {
                leaderRole = "Captain";
            } else if (foundLeader instanceof PatrolLeaderEntity) {
                leaderRole = "Patrol Leader";
            }

			int leaderX = foundLeader != null ? foundLeader.getBlockX() : 0;
			int leaderY = foundLeader != null ? foundLeader.getBlockY() : 0;
			int leaderZ = foundLeader != null ? foundLeader.getBlockZ() : 0;

			Main.SIMPLE_CHANNEL.send(
					PacketDistributor.PLAYER.with(() -> player),
					new MessageToClientUpdateGroupInspection(
							this.groupId,
							directCount,
							hasLeader,
							leaderName,
							leaderRole,
							leaderUUID,
							leaderX,
							leaderY,
							leaderZ
					)
			);
        });
    }

    @Override
    public MessageToServerRequestGroupInspection fromBytes(FriendlyByteBuf buf) {
        this.groupId = buf.readInt();
        return this;
    }

    @Override
    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(this.groupId);
    }
}