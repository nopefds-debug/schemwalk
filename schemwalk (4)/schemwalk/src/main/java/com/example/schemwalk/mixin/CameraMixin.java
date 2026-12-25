package com.example.schemwalk.mixin;

import com.example.schemwalk.Walker;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow protected abstract void setPos(Vec3d pos);

    @Inject(method = "update", at = @At("TAIL"))
    private void schemwalk$camera(World world, Entity focused, boolean third, boolean inverse, float tick, CallbackInfo ci) {
        if (!Walker.active) return;
        setPos(Walker.eye(tick));
        thirdPerson = false; // first person: your arm shows and the body left behind does not
    }
}
