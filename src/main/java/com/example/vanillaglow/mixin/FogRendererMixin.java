package com.example.vanillaglow.mixin;

import com.example.vanillaglow.VanillaGlowClient;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    // Ada 2 overload updateBuffer, jadi pakai descriptor lengkap (yang public, menerima FogData).
    @Inject(method = "updateBuffer(Lnet/minecraft/client/renderer/fog/FogData;)V", at = @At("HEAD"))
    private void vanillaglow$tweakFog(FogData data, CallbackInfo ci) {
        VanillaGlowClient.applyFog(data);
    }
}
