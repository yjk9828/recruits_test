package com.talhanation.recruits.entities;

import com.talhanation.recruits.TeamEvents;
import com.talhanation.recruits.util.FormationUtils;
import com.talhanation.recruits.world.RecruitsDiplomacyManager;
import com.talhanation.recruits.world.RecruitsPlayerInfo;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.minecraftforge.common.ForgeMod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class ScoutEntity extends CrossBowmanEntity implements ICompanion {

    private static final EntityDataAccessor<String> OWNER_NAME = SynchedEntityData.defineId(ScoutEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> SCOUT_MODE_ID = SynchedEntityData.defineId(ScoutEntity.class, EntityDataSerializers.BYTE);
    private long lastCombatMsgTick = -600;

    private final Predicate<ItemEntity> ALLOWED_ITEMS = (item) ->
            (!item.hasPickUpDelay() && item.isAlive() && getInventory().canAddItem(item.getItem()) && this.wantsToPickUp(item.getItem()));

    public enum ScoutMode {
        IDLE(0),
        SCOUTING(1),
        ADVANCED_SCOUTING(2),
        COMMANDING(3),
        SEARCHING_STRUCTURE(4),
        SEARCHING_LOST_RECRUITS(5);

        private final int index;
        ScoutMode(int index) { this.index = index; }
        public int getIndex() { return this.index; }
        public static ScoutMode fromIndex(int index) {
            for (ScoutMode m : ScoutMode.values()) {
                if (m.getIndex() == index) return m;
            }
            return IDLE;
        }
    }

    private ScoutMode scoutMode = ScoutMode.IDLE;

    public ScoutEntity(EntityType<? extends AbstractRecruitEntity> entityType, Level world) {
        super(entityType, world);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(OWNER_NAME, "");
        this.entityData.define(SCOUT_MODE_ID, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        // CrossBowmanEntity의 석궁/머스킷/대포/방패 Goal + Gunner 믹스인의 JEG 총기 Goal을 그대로 상속받음
        super.registerGoals();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        nbt.putInt("scoutTaskState", this.scoutMode.getIndex());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        if (nbt.contains("scoutTaskState")) {
            this.setTaskState(ScoutMode.fromIndex(nbt.getInt("scoutTaskState")));
        } else if (nbt.contains("taskState")) {
            this.setTaskState(ScoutMode.fromIndex(nbt.getInt("taskState")));
        }
    }

    public static AttributeSupplier.Builder setAttributes() {
        return Mob.createLivingAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(ForgeMod.SWIM_SPEED.get(), 0.3D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.1D)
                .add(Attributes.ATTACK_DAMAGE, 1.5D)
                .add(Attributes.FOLLOW_RANGE, 64.0D) // 정찰 스캔(200m)과 분리하여 불필요한 장거리 추격 방지
                .add(ForgeMod.ENTITY_REACH.get(), 0D)
                .add(Attributes.ATTACK_SPEED);
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, DifficultyInstance difficultyInstance, MobSpawnType reason, @Nullable SpawnGroupData data, @Nullable CompoundTag nbt) {
        // CrossBowmanEntity.finalizeSpawn()이 super.initSpawn()을 부르지 않으므로 바로 호출해도 안전함
        return super.finalizeSpawn(world, difficultyInstance, reason, data, nbt);
    }

    @Override
    public void initSpawn() {
        // CrossBowmanEntity.initSpawn()의 이름("Crossbowman")/그룹(2) 강제 설정을 피하기 위해 스카웃 전용 초기화 유지
        this.setDropEquipment();
        this.setPersistenceRequired();
        if (this.getOwner() != null) this.setOwnerName(this.getOwner().getName().getString());
        AbstractRecruitEntity.applySpawnValues(this);
    }

    @Override
    public Predicate<ItemEntity> getAllowedItems() {
        return ALLOWED_ITEMS;
    }

    @Override
    public boolean canHoldItem(ItemStack itemStack) {
        // 검을 제외한 원거리 무기(석궁, 활, JEG 총기 등) 착용 허용
        return !(itemStack.getItem() instanceof SwordItem);
    }

    @Override
    public AbstractRecruitEntity get() {
        return this;
    }

    @Override
    public void openSpecialGUI(Player player) {
    }

    public byte getTaskState() {
        return entityData.get(SCOUT_MODE_ID);
    }

    @Override
    public String getOwnerName() {
        return entityData.get(OWNER_NAME);
    }

    @Override
    public void setOwnerName(String name) {
        entityData.set(OWNER_NAME, name);
    }

    public void setTaskState(ScoutMode mode) {
        this.entityData.set(SCOUT_MODE_ID, (byte) mode.getIndex());
        this.scoutMode = mode;
    }

    @Override
    public boolean isAtMission() {
        return this.scoutMode != ScoutMode.IDLE;
    }

    public static class State {
        public static final ScoutMode IDLE = ScoutMode.IDLE;
        public static final ScoutMode SCOUTING = ScoutMode.SCOUTING;
        public static final ScoutMode ADVANCED_SCOUTING = ScoutMode.ADVANCED_SCOUTING;
        public static final ScoutMode COMMANDING = ScoutMode.COMMANDING;
        public static ScoutMode fromIndex(int i) { return ScoutMode.fromIndex(i); }
    }

    public void startTask(ScoutMode mode) {
        setTaskState(mode);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.getCommandSenderWorld().isClientSide()) {
            switch (this.scoutMode) {
                case SCOUTING -> tickScouting();
                case ADVANCED_SCOUTING -> tickAdvancedScouting();
                case COMMANDING -> tickCommanding();
                default -> {}
            }
        }
    }

    private void tickScouting() {
        if (this.tickCount % 400 == 0) {
            scanAndReportEnemies(0, 32, false);
        }
        if (this.tickCount % 400 == 0) {
            scanAndReportEnemies(33, 128, true);
        }
    }

    private void tickAdvancedScouting() {
        if (this.tickCount % 600 == 0) {
            scanAndReportEnemies(128, 160, true);
        }
        if ((this.tickCount + 300) % 1200 == 0) {
            scanAndReportEnemies(160, 200, true);
        }
    }

    private void tickCommanding() {
        if (this.tickCount % 100 == 0) {
            LivingEntity closeThreat = findNearestEnemyInCommandRange(0.0, 90.0);

            if (closeThreat != null) {
                this.broadcastStrategicFireCommand(null, false);
                return;
            }

            LivingEntity distantTarget = findNearestEnemyInCommandRange(90.0, 150.0);

            if (distantTarget != null) {
                double aimHeight = distantTarget.getBbHeight() * 0.75D;
                BlockPos targetPos = new BlockPos(
                        (int) (distantTarget.getX() + aimHeight),
                        (int) (distantTarget.getY() + aimHeight),
                        (int) (distantTarget.getZ() + aimHeight)
                );

                this.broadcastStrategicFireCommand(targetPos, true);

                if (this.tickCount - this.lastCombatMsgTick >= 600) {
                    sendCombatStatusToOwner();
                    this.lastCombatMsgTick = this.tickCount;
                }
            } else {
                this.broadcastStrategicFireCommand(null, false);
            }
        }

        if (this.tickCount % 100 == 90) {
            this.broadcastStrategicFireCommand(null, false);
        }
    }

    private void broadcastStrategicFireCommand(BlockPos targetPos, boolean shouldFire) {
        double commandRange = 32.0D;
        AABB searchBox = this.getBoundingBox().inflate(commandRange);

        List<AbstractRecruitEntity> artilleryUnits = this.getCommandSenderWorld()
                .getEntitiesOfClass(AbstractRecruitEntity.class, searchBox, (ally) ->
                        ally != this && // 스카웃 자신도 IStrategicFire이므로 자기 자신은 제외
                        ally.isAlive() &&
                        ally instanceof IStrategicFire &&
                        ally.getTeam() == this.getTeam() &&
                        ally.getOwnerUUID() != null &&
                        ally.getOwnerUUID().equals(this.getOwnerUUID()) &&
                        ally.getGroup() == this.getGroup()
                );

        for (AbstractRecruitEntity unit : artilleryUnits) {
            IStrategicFire artillery = (IStrategicFire) unit;
            if (shouldFire && targetPos != null) {
                artillery.setStrategicFirePos(targetPos);
                artillery.setShouldStrategicFire(true);
            } else {
                artillery.setShouldStrategicFire(false);
                artillery.setStrategicFirePos(null);
            }
        }
    }

    private LivingEntity findNearestEnemyInCommandRange(double minRange, double maxRange) {
        AABB searchBox = this.getBoundingBox().inflate(maxRange);

        List<LivingEntity> enemies = this.getCommandSenderWorld().getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                this::shouldTargetEntity
        );

        LivingEntity closest = null;
        double minDistanceSqr = Double.MAX_VALUE;
        double minRangeLimitSqr = minRange * minRange;
        double maxRangeLimitSqr = maxRange * maxRange;

        for (LivingEntity enemy : enemies) {
            double distSqr = this.distanceToSqr(enemy);
            if (distSqr >= minRangeLimitSqr && distSqr <= maxRangeLimitSqr) {
                if (distSqr < minDistanceSqr) {
                    if (canSeeTargetLongRange(enemy)) {
                        minDistanceSqr = distSqr;
                        closest = enemy;
                    }
                }
            }
        }
        return closest;
    }

    private void sendCombatStatusToOwner() {
        if (getOwner() == null) return;

        BlockPos myPos = this.blockPosition();
        MutableComponent message = Component.literal("Engaging Enemy at ")
                .withStyle(ChatFormatting.RED)
                .append(Component.literal("(" + myPos.getX() + ", " + myPos.getY() + ", " + myPos.getZ() + ")")
                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));

        sendMessageToOwner(message);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.getCommandSenderWorld().isClientSide()) {
            this.broadcastStrategicFireCommand(null, false);
        }
        super.remove(reason);
    }

    private boolean shouldTargetEntity(LivingEntity target) {
        if (target == null || target == this || !target.isAlive() || target.isSpectator()) return false;

        if (this.getOwnerUUID() != null && target.getUUID().equals(this.getOwnerUUID())) return false;

        if (target instanceof AbstractRecruitEntity recruitTarget) {
            if (this.getOwnerUUID() != null && this.getOwnerUUID().equals(recruitTarget.getOwnerUUID())) {
                return false;
            }
        }

        if (this.getTeam() != null && target.getTeam() != null) {
            if (this.getTeam().isAlliedTo(target.getTeam())) return false;
            if (this.getTeam().getName().equals(target.getTeam().getName())) return false;
        }

        if (!(target instanceof Player) && !(target instanceof AbstractRecruitEntity)) {
            return false;
        }

        int aggressionState = this.getState();
        if (aggressionState == 3) return false;
        if (aggressionState == 2) return true;

        Team myTeam = this.getTeam();
        String targetTeamID = target.getTeam() != null ? target.getTeam().getName() : null;
        RecruitsDiplomacyManager.DiplomacyStatus relation = RecruitsDiplomacyManager.DiplomacyStatus.NEUTRAL;

        if (myTeam != null && targetTeamID != null) {
            relation = TeamEvents.recruitsDiplomacyManager.getRelation(myTeam.getName(), targetTeamID);
        }

        if (aggressionState == 0) {
            return relation == RecruitsDiplomacyManager.DiplomacyStatus.ENEMY;
        }
        if (aggressionState == 1) {
            return relation != RecruitsDiplomacyManager.DiplomacyStatus.ALLY;
        }
        return false;
    }

    private List<LivingEntity> scanAndReportEnemies(double minRange, double maxRange, boolean requireLineOfSight) {
        if (getOwner() == null || this.getCommandSenderWorld().isClientSide()) return new ArrayList<>();

        List<LivingEntity> allDetected = new ArrayList<>();
        double minRangeSqr = minRange * minRange;
        double maxRangeSqr = maxRange * maxRange;

        List<ServerPlayer> players = this.getCommandSenderWorld().getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(maxRange), target -> {
            double d = this.distanceToSqr(target);
            if (d < minRangeSqr || d > maxRangeSqr) return false;
            if (requireLineOfSight && !canSeeTargetLongRange(target)) return false;
            return shouldTargetEntity(target);
        });

        for (ServerPlayer player : players) {
            RecruitsPlayerInfo playerInfo = new RecruitsPlayerInfo(player.getUUID(), player.getName().getString(), TeamEvents.recruitsTeamManager.getTeamByStringID(player.getTeam() != null ? player.getTeam().getName() : ""));
            ScoutingResult result = new ScoutingResult(playerInfo, 0, (int) Math.sqrt(this.distanceToSqr(player)), player.blockPosition());
            result.sendInfo(this);
            allDetected.add(player);
        }

        List<AbstractRecruitEntity> recruits = this.getCommandSenderWorld().getEntitiesOfClass(AbstractRecruitEntity.class, this.getBoundingBox().inflate(maxRange), target -> {
            double d = this.distanceToSqr(target);
            if (d < minRangeSqr || d > maxRangeSqr) return false;
            if (requireLineOfSight && !canSeeTargetLongRange(target)) return false;
            return shouldTargetEntity(target);
        });

        List<AbstractRecruitEntity> processList = new ArrayList<>(recruits);
        final double SQUAD_RADIUS_SQUARED = 32 * 32;

        while (!processList.isEmpty()) {
            AbstractRecruitEntity seed = processList.get(0);
            List<AbstractRecruitEntity> squad = processList.stream()
                    .filter(other -> seed.getTeam() == other.getTeam() && seed.distanceToSqr(other) < SQUAD_RADIUS_SQUARED)
                    .collect(Collectors.toList());

            if (!squad.isEmpty()) {
                Vec3 vec = FormationUtils.getCenterOfPositions(new ArrayList<>(squad), (ServerLevel) this.getCommandSenderWorld());
                BlockPos centerPos = new BlockPos((int) vec.x, (int) vec.y, (int) vec.z);
                ScoutingResult result = new ScoutingResult(squad.get(0).getTeam() != null ? squad.get(0).getTeam().getName() : "No Team", squad.size(), (int) Math.sqrt(this.distanceToSqr(vec)), centerPos);
                result.sendInfo(this);
            }
            processList.removeAll(squad);
        }

        allDetected.addAll(recruits);
        return allDetected;
    }

    private boolean canSeeTargetLongRange(Entity target) {
        Vec3 start = this.getEyePosition();
        Vec3 end = target.getEyePosition();

        return this.getCommandSenderWorld().clip(new net.minecraft.world.level.ClipContext(
                start, end,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,
                this
        )).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    private void sendMessageToOwner(Component message) {
        if (getOwner() != null) {
            MutableComponent prefix = Component.literal(this.getName().getString() + ": ").withStyle(ChatFormatting.GOLD);
            this.getOwner().sendSystemMessage(prefix.append(message));
        }
    }

    private static class ScoutingResult {
        RecruitsPlayerInfo playerInfo;
        int recruitsCount;
        int distance;
        BlockPos coordinates;
        String team;

        ScoutingResult(RecruitsPlayerInfo playerInfo, int recruits, int distance, BlockPos coordinates) {
            this.playerInfo = playerInfo; this.recruitsCount = recruits; this.distance = distance; this.coordinates = coordinates;
        }
        ScoutingResult(String team, int recruits, int distance, BlockPos coordinates) {
            this((RecruitsPlayerInfo) null, recruits, distance, coordinates); this.team = team;
        }
        public void sendInfo(ScoutEntity scout) {
            Component coords = Component.literal("at (" + coordinates.getX() + ", " + coordinates.getY() + ", " + coordinates.getZ() + ")").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
            Component dist = Component.literal(distance + "m").withStyle(ChatFormatting.RED);

            if (playerInfo != null) {
                scout.sendMessageToOwner(Component.literal("Found Player: ").append(playerInfo.getName()).append(" ").append(dist).append(" ").append(coords));
            } else if (team != null) {
                scout.sendMessageToOwner(Component.literal("Found Squad: " + recruitsCount + " units of " + team + " ").append(dist).append(" ").append(coords));
            }
        }
    }
}