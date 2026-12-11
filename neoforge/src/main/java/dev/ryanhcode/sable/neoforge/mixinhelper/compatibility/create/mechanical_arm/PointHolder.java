package dev.ryanhcode.sable.neoforge.mixinhelper.compatibility.create.mechanical_arm;

import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import net.createmod.catnip.api.nbt.NBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import org.apache.commons.lang3.mutable.MutableBoolean;

import java.util.Optional;

/**
 * A point holder to record and gather information from ArmInteractionPoints
 *
 * @param pos The position of this holder
 * @param interactionMode the ArmInteractionPoint mode of this holder
 * @param covered Whether this point holder is being covered by an ArmInteractionPoint
 */
public record PointHolder(BlockPos pos, ArmInteractionPoint.Mode interactionMode, MutableBoolean covered) {

    public CompoundTag serialize(final BlockPos anchor) {
        final CompoundTag tag = new CompoundTag();
        final Tag pos = dev.ryanhcode.sable.port.SableNbt.writeBlockPos(this.pos.subtract(anchor));

        tag.put("pos", pos);
        dev.ryanhcode.sable.port.SableNbt.writeEnum(tag, "mode", this.interactionMode);

        return tag;
    }

    public static PointHolder deserialize(final CompoundTag tag, final BlockPos anchor) {
        final Optional<BlockPos> pos = dev.ryanhcode.sable.port.SableNbt.readBlockPos(tag, "pos");

        return pos.map(blockPos -> new PointHolder(blockPos.offset(anchor), dev.ryanhcode.sable.port.SableNbt.readEnum(tag, "mode", ArmInteractionPoint.Mode.class), new MutableBoolean(false))).orElse(null);

    }

}
