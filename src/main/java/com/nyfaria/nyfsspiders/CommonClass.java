package com.nyfaria.nyfsspiders;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class CommonClass {

    private CommonClass() {
    }

    public static BlockPos blockPos(double x, double y, double z) {
        return new BlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
    }

    public static BlockPos blockPos(Vec3 vec3) {
        return blockPos(vec3.x, vec3.y, vec3.z);
    }
}
