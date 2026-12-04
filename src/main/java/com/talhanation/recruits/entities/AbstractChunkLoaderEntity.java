package com.talhanation.recruits.entities;

import com.talhanation.recruits.Main;
import com.talhanation.recruits.config.RecruitsServerConfig;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.world.ForgeChunkManager;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public abstract class AbstractChunkLoaderEntity extends AbstractRecruitEntity {
    private Optional<RecruitsChunk> loadedChunk = Optional.empty();

    public AbstractChunkLoaderEntity(EntityType<? extends AbstractChunkLoaderEntity> entityType, Level world) {
        super(entityType, world);
    }

    ///////////////////////////////////TICK/////////////////////////////////////////

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;

        if (shouldLoadChunk() && RecruitsServerConfig.RecruitsChunkLoading.get()) {
            updateChunkLoading();
        } else if (loadedChunk.isPresent()) {
            // 조건이 꺼지거나 Config가 비활성화되면 기존 청크 로딩 즉시 해제
            releaseLoadedChunks();
        }
    }

    public boolean shouldLoadChunk() {
        return true;
    }

    public void updateChunkLoading() {
        if (!(this.level() instanceof ServerLevel)) return;

        RecruitsChunk currentChunk = new RecruitsChunk(this.chunkPosition().x, this.chunkPosition().z);

        if (loadedChunk.isEmpty()) {
            // 최초 로딩 시 중심 청크뿐만 아니라 3x3 전체 청크를 강제 로딩
            Set<RecruitsChunk> initialChunks = getSetOfChunks(currentChunk);
            initialChunks.forEach(chunk -> this.setForceChunk(chunk, true));
            loadedChunk = Optional.of(currentChunk);

        } else if (!currentChunk.equals(loadedChunk.get())) {
            Set<RecruitsChunk> toForce = getSetOfChunks(currentChunk);
            Set<RecruitsChunk> toUnForce = getSetOfChunks(loadedChunk.get());
            Set<RecruitsChunk> prevForced = getSetOfChunks(loadedChunk.get());

            // 겹치는 청크는 언로드 대상과 신규 로드 대상에서 각각 제외
            toUnForce.removeAll(toForce);
            toForce.removeAll(prevForced);

            toUnForce.forEach(chunk -> this.setForceChunk(chunk, false));
            toForce.forEach(chunk -> this.setForceChunk(chunk, true));
            loadedChunk = Optional.of(currentChunk);
        }
    }

    /**
     * 현재 강제 로딩 중인 3x3 청크를 모두 해제하고 상태를 초기화합니다.
     */
    public void releaseLoadedChunks() {
        if (!this.level().isClientSide()) {
            loadedChunk.ifPresent(chunk -> {
                this.getSetOfChunks(chunk).forEach(c -> this.setForceChunk(c, false));
            });
            loadedChunk = Optional.empty();
        }
    }

    ////////////////////////////////////DATA////////////////////////////////////

    @Override
    public void addAdditionalSaveData(CompoundTag nbt) {
        super.addAdditionalSaveData(nbt);
        loadedChunk.ifPresent(chunk -> {
            nbt.putInt("chunkX", chunk.x);
            nbt.putInt("chunkZ", chunk.z);
        });
    }

    @Override
    public void readAdditionalSaveData(CompoundTag nbt) {
        super.readAdditionalSaveData(nbt);
        if (nbt.contains("chunkX") && nbt.contains("chunkZ")) {
            int x = nbt.getInt("chunkX");
            int z = nbt.getInt("chunkZ");
            loadedChunk = Optional.of(new RecruitsChunk(x, z));
        }
    }

    ////////////////////////////////////GET////////////////////////////////////

    private Set<RecruitsChunk> getSetOfChunks(RecruitsChunk chunk) {
        Set<RecruitsChunk> set = new HashSet<>();
        for (int i = -1; i <= 1; i++) {
            for (int k = -1; k <= 1; k++) {
                set.add(new RecruitsChunk(chunk.x + i, chunk.z + k));
            }
        }
        return set;
    }

    ////////////////////////////////////SET////////////////////////////////////

    private void setForceChunk(RecruitsChunk chunk, boolean add) {
        if (this.level() instanceof ServerLevel serverLevel) {
            ForgeChunkManager.forceChunk(serverLevel, Main.MOD_ID, this, chunk.x, chunk.z, add, false);
        }
    }

    @Override
    public void die(DamageSource dmg) {
        super.die(dmg);
        releaseLoadedChunks();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        // 사망 외의 모든 제거(/kill, 디스폰, discard 등) 시에도 청크 고정 해제 보장
        releaseLoadedChunks();
        super.remove(reason);
    }

    public static class RecruitsChunk {
        public final int x;
        public final int z;

        public RecruitsChunk(ChunkPos chunkPosition) {
            this(chunkPosition.x, chunkPosition.z);
        }

        public RecruitsChunk(int x, int z) {
            this.x = x;
            this.z = z;
        }

        public boolean isSame(RecruitsChunk otherChunk) {
            return otherChunk != null && this.x == otherChunk.x && this.z == otherChunk.z;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof RecruitsChunk that)) return false;
            return this.x == that.x && this.z == that.z;
        }

        @Override
        public int hashCode() {
            return Objects.hash(x, z);
        }

        public RecruitsChunk getNextChunk(Direction direction) {
            return switch (direction) {
                case NORTH -> new RecruitsChunk(this.x, this.z - 1);
                case EAST -> new RecruitsChunk(this.x + 1, this.z);
                case SOUTH -> new RecruitsChunk(this.x, this.z + 1);
                case WEST -> new RecruitsChunk(this.x - 1, this.z);
                default -> null;
            };
        }

        public static List<RecruitsChunk> getSurroundingChunks(@NotNull AbstractChunkLoaderEntity.RecruitsChunk currentChunk) {
            List<RecruitsChunk> list = new ArrayList<>();
            for (int i = -1; i <= 1; i++) {
                for (int k = -1; k <= 1; k++) {
                    list.add(new RecruitsChunk(currentChunk.x + i, currentChunk.z + k));
                }
            }
            return list;
        }

        public static List<RecruitsChunk> getChunksToUnload(List<RecruitsChunk> currentChunks, List<RecruitsChunk> prevChunks) {
            List<RecruitsChunk> list = new ArrayList<>();
            for (RecruitsChunk prevChunk : prevChunks) {
                boolean stillLoaded = false;
                for (RecruitsChunk currentChunk : currentChunks) {
                    if (currentChunk.isSame(prevChunk)) {
                        stillLoaded = true;
                        break;
                    }
                }
                if (!stillLoaded) {
                    list.add(prevChunk);
                }
            }
            return list;
        }
    }
}