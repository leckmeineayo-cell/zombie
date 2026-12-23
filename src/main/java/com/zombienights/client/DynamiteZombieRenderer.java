package com.zombienights.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zombienights.DynamiteZombie;
import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;

/** Рисует динамитчика: перед ним в руках целый блок динамита, как у эндермена блок. */
public class DynamiteZombieRenderer extends ZombieRenderer {

    public DynamiteZombieRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.addLayer(new CarriedTntLayer(this, context.getBlockRenderDispatcher()));
    }

    private static final class CarriedTntLayer extends RenderLayer<Zombie, ZombieModel<Zombie>> {
        private final BlockRenderDispatcher blocks;

        CarriedTntLayer(RenderLayerParent<Zombie, ZombieModel<Zombie>> parent, BlockRenderDispatcher blocks) {
            super(parent);
            this.blocks = blocks;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, Zombie zombie,
                           float limbSwing, float limbSwingAmount, float partialTick,
                           float ageInTicks, float netHeadYaw, float headPitch) {
            if (!(zombie instanceof DynamiteZombie dynamite) || !dynamite.hasTnt()) {
                return;
            }
            pose.pushPose();
            // перед руками на высоте плеч (в этой системе координат ось Y смотрит вниз, вперёд это -Z)
            pose.translate(0.0D, 0.25D, -0.55D);
            pose.scale(-0.6F, -0.6F, 0.6F);
            pose.translate(-0.5D, -0.5D, -0.5D);
            this.blocks.renderSingleBlock(Blocks.TNT.defaultBlockState(), pose, buffer, light,
                    OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }
}
