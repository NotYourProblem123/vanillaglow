package com.example.vanillaglow.mixin;

import com.example.vanillaglow.VanillaGlowClient;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * Hujan miring: prepareInstances() membuat tiap kolom hujan dari 4 vertex lewat
 * VertexConsumer.addVertex(x, y, z) dengan y relatif ke kamera. Kita geser x dan z
 * sebanding dengan y (shear), jadi semua tetesan miring searah, tanpa shader.
 */
@Mixin(WeatherEffectRenderer.class)
public abstract class WeatherEffectRendererMixin {

    @ModifyArgs(
        method = "prepareInstances",
        at = @At(value = "INVOKE",
                 target = "Lcom/mojang/blaze3d/vertex/VertexConsumer;addVertex(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private void vanillaglow$slantRain(Args args) {
        if (!com.example.vanillaglow.VGConfig.get().rainSlant) return;
        float x = args.get(0);
        float y = args.get(1);
        float z = args.get(2);
        args.set(0, x + VanillaGlowClient.windX() * y);
        args.set(2, z + VanillaGlowClient.windZ() * y);
    }
}
