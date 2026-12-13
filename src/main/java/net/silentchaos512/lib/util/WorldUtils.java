package net.silentchaos512.lib.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

@SuppressWarnings("unused")
public final class WorldUtils {
    private WorldUtils() {throw new IllegalAccessError("Utility class");}

    /**
     * Gets blocks in a cube with sides of length {@code 2 * range + 1} and centered on centerPos.
     *
     * @param level     The world
     * @param centerPos The center position
     * @param range     The "radius"
     * @param getter    The method to get desired objects. Return empty optionals if the object at the
     *                  given position is not wanted.
     * @param <T>       The type of object being collected
     * @return A map of BlockPos to T produced by getter
     */
    public static <T> Map<BlockPos, T> getBlocksInArea(Level level, BlockPos centerPos, int range, BiFunction<Level, BlockPos, Optional<T>> getter) {
        int xMin = centerPos.getX() - range;
        int xMax = centerPos.getX() + range;
        int yMin = centerPos.getY() - range;
        int yMax = centerPos.getY() + range;
        int zMin = centerPos.getZ() - range;
        int zMax = centerPos.getZ() + range;
        return getBlocks(level, xMin, yMin, zMin, xMax, yMax, zMax, getter);
    }

    /**
     * Gets blocks in a spherical area centered on centerPos and with the given radius.
     *
     * @param level     The world
     * @param centerPos The center position
     * @param radius    The radius of the sphere
     * @param getter    The method to get desired objects. Return empty optionals if the object at the
     *                  given position is not wanted.
     * @param <T>       The type of object being collected
     * @return A map of BlockPos to T produced by getter
     */
    public static <T> Map<BlockPos, T> getBlocksInSphere(Level level, BlockPos centerPos, int radius, BiFunction<Level, BlockPos, Optional<T>> getter) {
        final int radiusSq = radius * radius;
        int xMin = centerPos.getX() - radius;
        int xMax = centerPos.getX() + radius;
        int yMin = centerPos.getY() - radius;
        int yMax = centerPos.getY() + radius;
        int zMin = centerPos.getZ() - radius;
        int zMax = centerPos.getZ() + radius;
        return getBlocks(level, xMin, yMin, zMin, xMax, yMax, zMax, (level1, otherPos) -> {
            if (MCMathUtils.distanceSq(centerPos, otherPos) <= radiusSq) {
                return getter.apply(level1, otherPos);
            }
            return Optional.empty();
        });
    }

    /**
     * Gets objects from the world (usually blocks or block entities) using the specified getter.
     *
     * @param level  The world
     * @param xMin   X position start
     * @param yMin   Y position start
     * @param zMin   Z position start
     * @param xMax   X position end
     * @param yMax   Y position end
     * @param zMax   Z position end
     * @param getter The method to get desired objects. Return empty optionals if the object at the
     *               given position is not wanted.
     * @param <T>    The type of object being collected
     * @return A map of BlockPos to T produced by getter
     */
    @SuppressWarnings("MethodWithTooManyParameters")
    public static <T> Map<BlockPos, T> getBlocks(Level level, int xMin, int yMin, int zMin, int xMax, int yMax, int zMax, BiFunction<Level, BlockPos, Optional<T>> getter) {
        Map<BlockPos, T> map = new LinkedHashMap<>();
        if (!hasChunksAt(level, xMin, yMin, zMin, xMax, yMax, zMax)) {
            return map;
        }

        BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();
        for (int x = xMin; x <= xMax; ++x) {
            for (int y = yMin; y <= yMax; ++y) {
                for (int z = zMin; z <= zMax; ++z) {
                    BlockPos pos = new BlockPos(x, y, z);
                    getter.apply(level, blockPos.set(x, y, z)).ifPresent(t -> map.put(pos, t));
                }
            }
        }

        return map;
    }

    private static boolean hasChunksAt(Level level, int xMin, int yMin, int zMin, int xMax, int yMax, int zMax) {
        if (yMax < level.getMinY() || yMin > level.getMaxY()) {
            return false;
        }

        int minChunkX = SectionPos.blockToSectionCoord(xMin);
        int maxChunkX = SectionPos.blockToSectionCoord(xMax);
        int minChunkZ = SectionPos.blockToSectionCoord(zMin);
        int maxChunkZ = SectionPos.blockToSectionCoord(zMax);
        for (int chunkX = minChunkX; chunkX <= maxChunkX; ++chunkX) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; ++chunkZ) {
                if (!level.hasChunk(chunkX, chunkZ)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static <T extends BlockEntity> Map<BlockPos, T> getBlockEntitiesInArea(Class<? extends T> clazz, Level level, BlockPos centerPos, int range) {
        int xMin = centerPos.getX() - range;
        int xMax = centerPos.getX() + range;
        int yMin = centerPos.getY() - range;
        int yMax = centerPos.getY() + range;
        int zMin = centerPos.getZ() - range;
        int zMax = centerPos.getZ() + range;
        return getBlockEntities(clazz, level, xMin, yMin, zMin, xMax, yMax, zMax);
    }

    public static <T extends BlockEntity> Map<BlockPos, T> getBlockEntitiesInSphere(Class<? extends T> clazz, Level level, BlockPos centerPos, int radius) {
        final int radiusSq = radius * radius;
        int xMin = centerPos.getX() - radius;
        int xMax = centerPos.getX() + radius;
        int yMin = centerPos.getY() - radius;
        int yMax = centerPos.getY() + radius;
        int zMin = centerPos.getZ() - radius;
        int zMax = centerPos.getZ() + radius;
        return getBlocks(level, xMin, yMin, zMin, xMax, yMax, zMax, (level1, otherPos) -> {
            if (MCMathUtils.distanceSq(centerPos, otherPos) <= radiusSq) {
                return getBlockEntityOfType(clazz, otherPos, level1);
            }
            return Optional.empty();
        });
    }

    @SuppressWarnings("MethodWithTooManyParameters")
    public static <T extends BlockEntity> Map<BlockPos, T> getBlockEntities(Class<? extends T> clazz, Level level, int xMin, int yMin, int zMin, int xMax, int yMax, int zMax) {
        return getBlocks(level, xMin, yMin, zMin, xMax, yMax, zMax, (level1, pos) ->
                getBlockEntityOfType(clazz, pos, level1));
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> Optional<T> getBlockEntityOfType(Class<? extends T> clazz, BlockPos pos, BlockGetter level) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return clazz.isInstance(blockEntity) ? Optional.of((T) blockEntity) : Optional.empty();
    }
}
