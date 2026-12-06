package com.talhanation.recruits.network;

import com.talhanation.recruits.Main;
import com.talhanation.recruits.entities.AbstractLeaderEntity;
import com.talhanation.recruits.inventory.PatrolLeaderContainer;
import de.maxhenkel.corelib.net.Message;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
public class MessageToServerOpenRemoteLeaderScreen implements Message<MessageToServerOpenRemoteLeaderScreen> {

    private UUID leaderUUID;

    public MessageToServerOpenRemoteLeaderScreen() {
    }

    public MessageToServerOpenRemoteLeaderScreen(UUID leaderUUID) {
        this.leaderUUID = leaderUUID;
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

            Entity entity = serverLevel.getEntity(this.leaderUUID);
            if (!(entity instanceof AbstractLeaderEntity leader) || !leader.isAlive()) return;

            // 소유자 확인 (필요 시 팀/권한 조건 추가 가능)
            if (leader.getOwnerUUID() != null && !leader.getOwnerUUID().equals(player.getUUID())) return;

            NetworkHooks.openScreen(player, new MenuProvider() {
                @Override
                public @NotNull Component getDisplayName() {
                    return leader.getName();
                }

                @Override
                public AbstractContainerMenu createMenu(int windowId, @NotNull Inventory playerInventory, @NotNull Player playerEntity) {
                    return new PatrolLeaderContainer(windowId, playerEntity, leader);
                }
            }, buf -> buf.writeUUID(leader.getUUID()));

            int armySize = leader.army != null ? leader.army.getTotalUnits() : leader.getArmySize();
            Main.SIMPLE_CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new MessageToClientUpdateLeaderScreen(leader.WAYPOINTS, leader.WAYPOINT_ITEMS, armySize)
            );
        });
    }

    @Override
    public MessageToServerOpenRemoteLeaderScreen fromBytes(FriendlyByteBuf buf) {
        this.leaderUUID = buf.readUUID();
        return this;
    }

    @Override
    public void toBytes(FriendlyByteBuf buf) {
        buf.writeUUID(this.leaderUUID);
    }
}