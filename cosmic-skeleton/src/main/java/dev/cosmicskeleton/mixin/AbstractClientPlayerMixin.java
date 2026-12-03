package dev.cosmicskeleton.mixin;

import dev.cosmicskeleton.CosmicConfig;
import dev.cosmicskeleton.CosmicSkeletonClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void cosmicskeleton$override(CallbackInfoReturnable<PlayerSkin> cir) {
        if (!CosmicSkeletonClient.shouldApply((AbstractClientPlayer) (Object) this)) {
            return;
        }
        PlayerSkin orig = cir.getReturnValue();
        PlayerModelType model = CosmicConfig.get().slim ? PlayerModelType.SLIM : PlayerModelType.WIDE;
        cir.setReturnValue(new PlayerSkin(
                CosmicSkeletonClient.body(),
                orig.cape(),
                orig.elytra(),
                model,
                true));
    }
}
