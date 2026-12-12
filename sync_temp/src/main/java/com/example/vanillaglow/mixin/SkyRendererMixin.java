package com.example.vanillaglow.mixin;

import com.example.vanillaglow.sky.SkyLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Menempelkan lapisan langit statis (aurora, pelangi) ke renderer langit vanilla.
 *  - render(...) HEAD: update mesh sebelum render pass dibuka.
 *  - renderSunMoonAndStars(...) TAIL: gambar ke pass yang sama, setelah bintang.
 */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {

    @Inject(method = "render(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V",
            at = @At("HEAD"))
    private void vanillaglow$prepare(GpuBufferSlice fog, SkyRenderState state, CallbackInfo ci) {
        SkyLayer.prepare();
    }

    @Inject(method = "renderSunMoonAndStars(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/blaze3d/vertex/PoseStack;FFFLnet/minecraft/world/level/MoonPhase;FF)V",
            at = @At("TAIL"))
    private void vanillaglow$draw(RenderPass pass, PoseStack pose, float sunAngle, float moonAngle, float starAngle,
                                  MoonPhase phase, float rainBrightness, float starBrightness, CallbackInfo ci) {
        SkyLayer.draw(pass, pose);
    }
}
