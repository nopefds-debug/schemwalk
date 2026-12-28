package com.example.schemwalk;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** A right leg made of stacked cash, drawn in place of your own. */
final class MoneyLeg extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    private static final Identifier TEXTURE = Identifier.of("schemwalk", "textures/entity/money_leg.png");
    private final ModelPart leg;

    MoneyLeg(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
        ModelData data = new ModelData();
        data.getRoot().addChild("leg", ModelPartBuilder.create().uv(0, 0).cuboid(-2f, 0f, -2f, 4f, 12f, 4f), ModelTransform.NONE);
        leg = TexturedModelData.of(data, 16, 16).createModel();
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                       PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!Settings.moneyLeg() || mc.player == null || state.id != mc.player.getId() || state.invisible) return;
        matrices.push();
        getContextModel().rightLeg.applyTransform(matrices); // swing with your real leg
        queue.submitModelPart(leg, matrices, RenderLayers.entityCutoutNoCull(TEXTURE), light, OverlayTexture.DEFAULT_UV, null);
        matrices.pop();
    }
}
