package com.talhanation.recruits.client.gui.group;

import com.mojang.blaze3d.systems.RenderSystem;
import com.talhanation.recruits.Main;
import com.talhanation.recruits.network.MessageToServerOpenRemoteLeaderScreen;
import com.talhanation.recruits.network.MessageToServerRequestGroupInspection;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.gui.widget.ExtendedButton;

import javax.annotation.Nullable;
import java.util.UUID;

@OnlyIn(Dist.CLIENT)
public class GroupInspectionScreen extends Screen {

    private static final ResourceLocation TEXTURE = new ResourceLocation(Main.MOD_ID, "textures/gui/gui_big.png");
    private static final int TEX_WIDTH = 256;
    private static final int TEX_HEIGHT = 256;

    private final Screen parent;
    private final Player player;
    private final RecruitsGroup group;

    private int imageWidth = 200;
    private int imageHeight = 160;
    private int leftPos;
    private int topPos;

    private int directMemberCount;
    private boolean hasLeader;
    private String leaderName = "None";
    private String leaderRole = "-";
    @Nullable
    private UUID leaderUUID;
    private int leaderX;
    private int leaderY;
    private int leaderZ;

    // 리더 이름 클릭 영역 및 더블클릭 상태
    private int leaderClickMinX;
    private int leaderClickMaxX;
    private int leaderClickMinY;
    private int leaderClickMaxY;
    private long lastLeaderClickTime = 0L;

    public GroupInspectionScreen(Screen parent, Player player, RecruitsGroup group) {
        super(Component.literal("Group Status: " + (group != null ? group.getName() : "")));
        this.parent = parent;
        this.player = player;
        this.group = group;
        this.directMemberCount = group != null ? group.getCount() : 0;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;

        if (this.group != null) {
            Main.SIMPLE_CHANNEL.sendToServer(new MessageToServerRequestGroupInspection(this.group.getId()));
        }

        this.addRenderableWidget(new ExtendedButton(
                this.leftPos + this.imageWidth - 68,
                this.topPos + this.imageHeight - 28,
                58,
                20,
                Component.literal("Back"),
                button -> {
                    if (this.minecraft != null) {
                        this.minecraft.setScreen(this.parent);
                    }
                }
        ));
    }

    public void updateInspectionData(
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
        if (this.group == null || this.group.getId() != groupId) return;
        this.directMemberCount = directMemberCount;
        this.hasLeader = hasLeader;
        this.leaderName = (leaderName != null && !leaderName.isEmpty()) ? leaderName : "None";
        this.leaderRole = (leaderRole != null && !leaderRole.isEmpty()) ? leaderRole : "-";
        this.leaderUUID = leaderUUID;
        this.leaderX = leaderX;
        this.leaderY = leaderY;
        this.leaderZ = leaderZ;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics);

        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        guiGraphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, TEX_WIDTH, TEX_HEIGHT);

        super.render(guiGraphics, mouseX, mouseY, partialTick);

        int textX = this.leftPos + 14;
        int textY = this.topPos + 14;
        int color = 0x222222;

        String groupName = this.group != null ? this.group.getName() : "Unknown";
        int groupId = this.group != null ? this.group.getId() : -1;

        guiGraphics.drawString(this.font, "Group: " + groupName + " (#" + groupId + ")", textX, textY, color, false);
        guiGraphics.drawString(this.font, "Direct Members: " + this.directMemberCount, textX, textY + 18, color, false);

        String prefix = "Group Leader: ";
        String leaderPart = this.hasLeader
                ? this.leaderName + " [" + this.leaderRole + "]"
                : "None";
        int leaderLineY = textY + 36;

        guiGraphics.drawString(this.font, prefix, textX, leaderLineY, color, false);
        int nameX = textX + this.font.width(prefix);
        boolean isHoveringLeader = this.hasLeader
                && mouseX >= nameX && mouseX <= nameX + this.font.width(leaderPart)
                && mouseY >= leaderLineY - 1 && mouseY <= leaderLineY + this.font.lineHeight + 1;

        int nameColor = this.hasLeader ? (isHoveringLeader ? 0x0055AA : 0x111111) : 0x555555;
        guiGraphics.drawString(this.font, leaderPart, nameX, leaderLineY, nameColor, false);

        this.leaderClickMinX = nameX;
        this.leaderClickMaxX = nameX + this.font.width(leaderPart);
        this.leaderClickMinY = leaderLineY - 1;
        this.leaderClickMaxY = leaderLineY + this.font.lineHeight + 1;

        String posText = this.hasLeader
                ? "Position: (" + this.leaderX + ", " + this.leaderY + ", " + this.leaderZ + ")"
                : "Position: -";
        guiGraphics.drawString(this.font, posText, textX, textY + 54, color, false);

        if (this.hasLeader) {
            guiGraphics.drawString(this.font, "Double-click leader name to open Patrol GUI", textX, textY + 74, 0x444444, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.hasLeader && this.leaderUUID != null) {
            boolean insideLeaderName = mouseX >= this.leaderClickMinX && mouseX <= this.leaderClickMaxX
                    && mouseY >= this.leaderClickMinY && mouseY <= this.leaderClickMaxY;
            if (insideLeaderName) {
                long now = System.currentTimeMillis();
                if (now - this.lastLeaderClickTime <= 250L) {
                    this.lastLeaderClickTime = 0L;
                    Main.SIMPLE_CHANNEL.sendToServer(new MessageToServerOpenRemoteLeaderScreen(this.leaderUUID));
                    return true;
                }
                this.lastLeaderClickTime = now;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}