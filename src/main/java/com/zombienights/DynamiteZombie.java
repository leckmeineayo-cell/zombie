package com.zombienights;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Динамитчик: зомби в железном шлеме и золотых сапогах с динамитом в руках.
 * Один раз кидает динамит в сторону игрока. Взрыв бьёт только игроков (на 8 здоровья) и ломает только
 * блоки, которые построил игрок, в радиусе 5 блоков (см. {@link DynamiteEvents}).
 */
public class DynamiteZombie extends Zombie {

    /** Метка на брошенном динамите, по ней взрыв узнаёт «свой» динамит. */
    public static final String TNT_TAG = "zombienights_dynamite";

    private static final EntityDataAccessor<Boolean> HAS_TNT =
            SynchedEntityData.defineId(DynamiteZombie.class, EntityDataSerializers.BOOLEAN);

    /** С какого расстояния кидает динамит. */
    private static final double THROW_RANGE = 14.0D;
    /** Через сколько тиков после броска динамит взрывается (2 секунды). */
    private static final int FUSE = 40;

    public DynamiteZombie(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(HAS_TNT, true);
    }

    /** Есть ли ещё динамит в руках (по этому флагу клиент рисует динамит перед зомби). */
    public boolean hasTnt() {
        return this.entityData.get(HAS_TNT);
    }

    private void setHasTnt(boolean value) {
        this.entityData.set(HAS_TNT, value);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("ZnHasTnt", hasTnt());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("ZnHasTnt")) {
            setHasTnt(tag.getBoolean("ZnHasTnt"));
        }
    }

    /** Железный шлем и золотые сапоги. */
    public void equipDynamite() {
        setBaby(false);
        setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
        setDropChance(EquipmentSlot.HEAD, 0.0F);
        setDropChance(EquipmentSlot.FEET, 0.0F);
        setCanPickUpLoot(false);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive() || !hasTnt() || tickCount % 5 != 0) {
            return;
        }
        LivingEntity target = getTarget();
        if (target instanceof Player && target.isAlive()
                && distanceToSqr(target) <= THROW_RANGE * THROW_RANGE
                && hasLineOfSight(target)) {
            throwTnt(target);
        }
    }

    /** Бросок динамита по дуге в сторону игрока (один раз). */
    private void throwTnt(LivingEntity target) {
        Level level = level();
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        swing(InteractionHand.MAIN_HAND);
        setHasTnt(false);

        double sx = getX();
        double sy = getEyeY() - 0.3D;
        double sz = getZ();
        PrimedTnt tnt = new PrimedTnt(level, sx, sy, sz, this);
        tnt.addTag(TNT_TAG);
        tnt.setFuse(FUSE);

        // Динамит летит около секунды, поэтому целимся на место игрока и добавляем подъём против падения
        double dx = target.getX() - sx;
        double dy = target.getY() - sy;
        double dz = target.getZ() - sz;
        double k = 1.0D / 16.6D;
        tnt.setDeltaMovement(dx * k, (dy + 7.4D) * k, dz * k);
        level.addFreshEntity(tnt);
        level.playSound(null, sx, sy, sz, SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 1.0F, 1.0F);
    }
}
