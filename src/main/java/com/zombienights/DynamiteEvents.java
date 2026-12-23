package com.zombienights;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Взрыв динамита динамитчика: 8 урона только игрокам, ломает только построенное игроком в радиусе 5 блоков. */
@Mod.EventBusSubscriber(modid = ZombieNights.MODID)
public final class DynamiteEvents {

    private static final double RADIUS = 5.0D;
    private static final float DAMAGE = 8.0F;

    private DynamiteEvents() {
    }

    @SubscribeEvent
    public static void onDetonate(ExplosionEvent.Detonate event) {
        Explosion explosion = event.getExplosion();
        Entity source = explosion.getDirectSourceEntity();
        if (!(source instanceof PrimedTnt tnt) || !tnt.getTags().contains(DynamiteZombie.TNT_TAG)) {
            return;
        }
        Level level = event.getLevel();
        Vec3 center = explosion.getPosition();

        // Блоки: только поставленные игроком и не дальше 5 блоков от центра
        event.getAffectedBlocks().removeIf(pos ->
                !PlayerBlocks.contains(pos) || pos.distToCenterSqr(center.x, center.y, center.z) > RADIUS * RADIUS);
        for (BlockPos pos : event.getAffectedBlocks()) {
            PlayerBlocks.remove(pos);
        }

        // Сущности: обычный урон от взрыва убираем (мобам и предметам ничего), игрокам ровно 8 здоровья
        event.getAffectedEntities().clear();
        AABB box = new AABB(center, center).inflate(RADIUS);
        for (Player player : level.getEntitiesOfClass(Player.class, box,
                p -> p.position().distanceTo(center) <= RADIUS)) {
            player.hurt(level.damageSources().explosion(explosion), DAMAGE);
        }
    }
}
