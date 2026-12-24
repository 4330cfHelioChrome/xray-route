package io.github.heliochrome.xrayroute.mixin;

import io.github.heliochrome.xrayroute.EntityEsp;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void xrayRoute$glow(Entity entity, CallbackInfoReturnable<Boolean> info) {
		if (EntityEsp.color(entity) >= 0) {
			info.setReturnValue(true);
		}
	}
}
