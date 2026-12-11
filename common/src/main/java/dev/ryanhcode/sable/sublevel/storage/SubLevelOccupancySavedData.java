package dev.ryanhcode.sable.sublevel.storage;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import dev.ryanhcode.sable.port.SableSavedData;

import java.util.BitSet;

/**
 * Stores the map for which plots are occupied
 */
public class SubLevelOccupancySavedData extends SavedData {
    public static final String FILE_ID = "sable_sub_level_occupancy";
    public static final SavedDataType<SubLevelOccupancySavedData> TYPE = SableSavedData.type(
            FILE_ID, SubLevelOccupancySavedData::new, SubLevelOccupancySavedData::load, SubLevelOccupancySavedData::save);
    private final ServerLevel level;

    private SubLevelOccupancySavedData(final ServerLevel level) {
        this.level = level;
    }

    public static SubLevelOccupancySavedData getOrLoad(final ServerLevel level) {
        return SableSavedData.getOrLoad(level, TYPE);
    }


    private static SubLevelOccupancySavedData load(final ServerLevel level, final CompoundTag tag) {
        final SubLevelOccupancySavedData data = new SubLevelOccupancySavedData(level);

        final long[] longArray = tag.getLongArray("sub_level_occupancy").orElseGet(() -> new long[0]);

        if (longArray.length > 0) {
            final BitSet occupancyData = BitSet.valueOf(longArray);
            final SubLevelContainer container = SubLevelContainer.getContainer(level);
            assert container != null : "Sub-level container is null";

            // clone into the container
            final BitSet occupancy = container.getOccupancy();
            occupancy.clear();
            occupancy.or(occupancyData);
        }

        return data;
    }

    private CompoundTag save() {
        final CompoundTag compoundTag = new CompoundTag();
        final SubLevelContainer container = SubLevelContainer.getContainer(this.level);
        assert container != null : "Sub-level container is null";

        final BitSet occupancy = container.getOccupancy();

        final long[] longArray = occupancy.toLongArray();

        compoundTag.putLongArray("sub_level_occupancy", longArray);

        return compoundTag;
    }
}