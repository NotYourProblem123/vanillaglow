package com.example.vanillaglow.mixin;

import com.example.vanillaglow.VanillaGlowClient;
import net.minecraft.client.renderer.CloudRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * CloudRenderer.prepare(int cloudColor, CloudStatus, float height, int range, Vec3 cam, long time, float pt)
 * Argumen int pertama = warna awan ARGB (alpha ikut). Kita campur dengan palet kita
 * dan kecilkan alpha supaya awan agak tembus saat sunset/senja.
 */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {

    @ModifyVariable(
        method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V",
        at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int vanillaglow$cloudColor(int vanillaArgb) {
        if (!com.example.vanillaglow.VGConfig.get().clouds || !com.example.vanillaglow.VGConfig.get().cirrusClouds) return vanillaArgb;
        return VanillaGlowClient.CLOUDS.tint(vanillaArgb);
    }
}
