package com.mcsport.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * Solid volleyball net. Two of these are stacked at the centre line so the ball
 * (and players) collide with the side faces but can travel over the top, which
 * is exactly how a real net divides the two courts. Purely a barrier — no
 * scoring or interaction logic lives here.
 */
public class VolleyballNetBlock extends Block {

    public VolleyballNetBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    public static BlockBehaviour.Properties defaultProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.SNOW)
                .strength(1.2F)
                .sound(net.minecraft.world.level.block.SoundType.WOOL)
                .noOcclusion();
    }
}
