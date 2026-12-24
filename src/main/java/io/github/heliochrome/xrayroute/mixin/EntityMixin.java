package io.github.heliochrome.xrayroute.mixin;

import io.github.heliochrome.xrayroute.EntityEsp;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin {
	/** Vanilla colors the glow outline with the team color. */
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void xrayRoute$color(CallbackInfoReturnable<Integer> info) {
		Entity self = (Entity) (Object) this;
		// The integrated server has its own entities on another thread.
		if (self.level().isClientSide()) {
			int color = EntityEsp.color(self);
			if (color >= 0) {
				info.setReturnValue(color);
			}
		}
	}
}
