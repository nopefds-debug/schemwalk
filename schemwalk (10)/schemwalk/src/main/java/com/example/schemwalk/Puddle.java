package com.example.schemwalk;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** Puddle splashes under your feet when you step or land. Works in normal play and walk mode. */
final class Puddle {
    private static Vec3d last;
    private static boolean wasGrounded = true;
    private static double walked;

    static void tick(MinecraftClient mc) {
        if (!Settings.puddle() || mc.player == null || mc.world == null || mc.isPaused()) {
            last = null;
            return;
        }
        Vec3d pos = Walker.active ? Walker.feet() : new Vec3d(mc.player.getX(), mc.player.getY(), mc.player.getZ());
        boolean grounded = Walker.active ? Walker.grounded() : mc.player.isOnGround();
        if (last == null || last.squaredDistanceTo(pos) > 16) { // just turned on or teleported
            last = pos;
            wasGrounded = grounded;
            return;
        }
        if (grounded && !wasGrounded) {
            splash(mc.world, pos, 0.8, 28, 0.6f);
        } else if (grounded) {
            walked += Math.hypot(pos.x - last.x, pos.z - last.z);
            if (walked > 1.4) {
                walked = 0;
                splash(mc.world, pos, 0.4, 12, 0.25f);
            }
        }
        last = pos;
        wasGrounded = grounded;
    }

    private static void splash(ClientWorld world, Vec3d at, double radius, int drops, float volume) {
        for (int ring = 1; ring <= 2; ring++) {
            for (int i = 0; i < drops; i++) {
                double a = Math.PI * 2 * i / drops;
                double x = at.x + Math.cos(a) * radius * ring / 2, z = at.z + Math.sin(a) * radius * ring / 2;
                world.addParticleClient(ParticleTypes.SPLASH, false, false, x, at.y + 0.05, z, 0, 0, 0);
                world.addParticleClient(ParticleTypes.FISHING, false, false, x, at.y + 0.05, z, 0, 0.001, 0);
            }
        }
        float pitch = 1.2f + world.getRandom().nextFloat() * 0.4f;
        world.playSoundClient(at.x, at.y, at.z, SoundEvents.ENTITY_PLAYER_SPLASH, SoundCategory.PLAYERS, volume, pitch, false);
    }
}
