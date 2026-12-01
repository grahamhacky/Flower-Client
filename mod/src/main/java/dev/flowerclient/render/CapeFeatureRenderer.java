package dev.flowerclient.render;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/** Draws a Flower cape on players who own one. Kinematic sway (not full vanilla cape physics). */
public class CapeFeatureRenderer extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
    public CapeFeatureRenderer(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> ctx) {
        super(ctx);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light,
                       AbstractClientPlayerEntity entity, float limbAngle, float limbDistance, float tickDelta,
                       float animationProgress, float headYaw, float headPitch) {
        if (entity.isInvisible()) return;
        Identifier cape = CapeManager.capeFor(entity.getUuid());
        if (cape == null) return;

        // Authentic cape physics: lean out and flutter from the player's real movement
        // (same idea as vanilla capes, using the tracked cape-position fields).
        double dx = lerp(entity.prevCapeX, entity.capeX, tickDelta) - lerp(entity.prevX, entity.getX(), tickDelta);
        double dy = lerp(entity.prevCapeY, entity.capeY, tickDelta) - lerp(entity.prevY, entity.getY(), tickDelta);
        double dz = lerp(entity.prevCapeZ, entity.capeZ, tickDelta) - lerp(entity.prevZ, entity.getZ(), tickDelta);
        float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, entity.prevBodyYaw, entity.bodyYaw);
        double sin = MathHelper.sin(bodyYaw * ((float) Math.PI / 180F));
        double cos = -MathHelper.cos(bodyYaw * ((float) Math.PI / 180F));

        float vert = (float) dy * 10.0F;
        vert = MathHelper.clamp(vert, -6.0F, 32.0F);
        float swingOut = (float) (dx * sin + dz * cos) * 100.0F;
        swingOut = MathHelper.clamp(swingOut, 0.0F, 150.0F);
        float side = (float) (dx * cos - dz * sin) * 100.0F;
        side = MathHelper.clamp(side, -20.0F, 20.0F);

        // step flutter + a faint idle breeze so it's never dead still
        float flutter = MathHelper.sin(limbAngle * 0.6F) * 8.0F * Math.min(1.0F, limbDistance * 4.0F);
        float breeze = MathHelper.sin((entity.age + tickDelta) * 0.08F) * 1.5F;

        matrices.push();
        matrices.translate(0.0F, 0.0F, 0.125F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(6.0F + swingOut / 2.0F + vert + flutter + breeze));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side / 2.0F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0F - side / 2.0F));
        VertexConsumer vc = vertexConsumers.getBuffer(RenderLayer.getEntitySolid(cape));
        this.getContextModel().renderCape(matrices, vc, light, OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }

    private static double lerp(double a, double b, float t) { return a + (b - a) * t; }
}
