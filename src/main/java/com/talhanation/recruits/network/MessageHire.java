package com.talhanation.recruits.network;

import com.talhanation.recruits.CommandEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import de.maxhenkel.corelib.net.Message;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.network.chat.Component;
public class MessageHire implements Message<MessageHire> {

    private UUID player;
    private UUID recruit;

    public MessageHire() {
    }

    public MessageHire(UUID player, UUID recruit) {
        this.player = player;
        this.recruit = recruit;
    }

    public Dist getExecutingSide() {
        return Dist.DEDICATED_SERVER;
    }

	public void executeServerSide(NetworkEvent.Context context) {
		ServerPlayer player = Objects.requireNonNull(context.getSender());
		context.enqueueWork(() -> {
			if (player.getTeam() == null) {
				player.sendSystemMessage(Component.literal("§c소속된 파벌(팀)이 없어 병사를 고용할 수 없습니다."));
				return;
			}
			player.getCommandSenderWorld().getEntitiesOfClass(
					AbstractRecruitEntity.class,
					player.getBoundingBox().inflate(16.0D),
					v -> v.getUUID().equals(this.recruit) && v.isAlive()
			).forEach(recruit -> CommandEvents.handleRecruiting(player, recruit));
		});
	}

    public MessageHire fromBytes(FriendlyByteBuf buf) {
        this.player = buf.readUUID();
        this.recruit = buf.readUUID();
        return this;
    }

    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUUID(this.player);
        buf.writeUUID(this.recruit);
    }
}