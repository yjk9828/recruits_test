package com.talhanation.recruits.network;

import com.talhanation.recruits.client.gui.group.GroupInspectionScreen;
import de.maxhenkel.corelib.net.Message;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.UUID;

public class MessageToClientUpdateGroupInspection implements Message<MessageToClientUpdateGroupInspection> {

    private int groupId;
    private int directMemberCount;
    private boolean hasLeader;
    private String leaderName;
    private String leaderRole;
    private boolean hasLeaderUUID;
    @Nullable
    private UUID leaderUUID;
    private int leaderX;
    private int leaderY;
    private int leaderZ;

    public MessageToClientUpdateGroupInspection() {
        this.leaderName = "";
        this.leaderRole = "";
    }

    public MessageToClientUpdateGroupInspection(
            int groupId,
            int directMemberCount,
            boolean hasLeader,
            String leaderName,
            String leaderRole,
            @Nullable UUID leaderUUID,
            int leaderX,
            int leaderY,
            int leaderZ
    ) {
        this.groupId = groupId;
        this.directMemberCount = directMemberCount;
        this.hasLeader = hasLeader;
        this.leaderName = leaderName != null ? leaderName : "";
        this.leaderRole = leaderRole != null ? leaderRole : "";
        this.hasLeaderUUID = leaderUUID != null;
        this.leaderUUID = leaderUUID;
        this.leaderX = leaderX;
        this.leaderY = leaderY;
        this.leaderZ = leaderZ;
    }

    @Override
    public Dist getExecutingSide() {
        return Dist.CLIENT;
    }

    @Override
    public void executeClientSide(NetworkEvent.Context context) {
        context.enqueueWork(() -> {
            if (Minecraft.getInstance().screen instanceof GroupInspectionScreen screen) {
                screen.updateInspectionData(
                        this.groupId,
                        this.directMemberCount,
                        this.hasLeader,
                        this.leaderName,
                        this.leaderRole,
                        this.leaderUUID,
                        this.leaderX,
                        this.leaderY,
                        this.leaderZ
                );
            }
        });
    }

    @Override
    public MessageToClientUpdateGroupInspection fromBytes(FriendlyByteBuf buf) {
        this.groupId = buf.readInt();
        this.directMemberCount = buf.readInt();
        this.hasLeader = buf.readBoolean();
        this.leaderName = buf.readUtf();
        this.leaderRole = buf.readUtf();
        this.hasLeaderUUID = buf.readBoolean();
        this.leaderUUID = this.hasLeaderUUID ? buf.readUUID() : null;
        this.leaderX = buf.readInt();
        this.leaderY = buf.readInt();
        this.leaderZ = buf.readInt();
        return this;
    }

    @Override
    public void toBytes(FriendlyByteBuf buf) {
        buf.writeInt(this.groupId);
        buf.writeInt(this.directMemberCount);
        buf.writeBoolean(this.hasLeader);
        buf.writeUtf(this.leaderName != null ? this.leaderName : "");
        buf.writeUtf(this.leaderRole != null ? this.leaderRole : "");
        buf.writeBoolean(this.hasLeaderUUID && this.leaderUUID != null);
        if (this.hasLeaderUUID && this.leaderUUID != null) {
            buf.writeUUID(this.leaderUUID);
        }
        buf.writeInt(this.leaderX);
        buf.writeInt(this.leaderY);
        buf.writeInt(this.leaderZ);
    }
}