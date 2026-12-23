package com.zombienights;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Зомби с топором или киркой: если к игроку нельзя пройти, подходит к стене на пути и ОДИН раз ломает один блок или дверь
 * (топор: дерево, кирка: железная дверь, камень, булыжник, а ещё блоки железа, золота, меди и алмаза, их ломает
 * не сразу). После этого способность использована.
 */
public class BreakBlockGoal extends Goal {

    public static final String TAG_TOOL = "zombienights_tool";
    public static final String TAG_USED = "zombienights_used";

    public enum Kind {
        AXE("axe"),
        PICKAXE("pickaxe");

        public final String tag;

        Kind(String tag) {
            this.tag = tag;
        }

        public static Kind fromTag(String tag) {
            for (Kind k : values()) {
                if (k.tag.equals(tag)) {
                    return k;
                }
            }
            return null;
        }
    }

    private final Zombie mob;
    private final Kind kind;
    private int cooldown;
    private int ticks;
    /** Сколько тиков зомби уже ломает стену (для блоков, которые ломаются не сразу). */
    private int mined;
    private int mineTotal;
    private BlockPos wall;

    public BreakBlockGoal(Zombie mob, Kind kind) {
        this.mob = mob;
        this.kind = kind;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    private boolean used() {
        return mob.getPersistentData().getBoolean(TAG_USED);
    }

    public boolean canBreak(BlockState s) {
        if (kind == Kind.AXE) {
            return s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || s.is(BlockTags.WOODEN_DOORS)
                    || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(BlockTags.WOODEN_FENCES)
                    || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.WOODEN_SLABS)
                    || s.is(BlockTags.WOODEN_STAIRS);
        }
        return s.is(Blocks.IRON_DOOR) || s.is(Blocks.STONE) || s.is(Blocks.COBBLESTONE)
                || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.STONE_BRICKS) || breakTicks(s) > 0;
    }

    private static boolean isCopper(BlockState s) {
        return s.is(Blocks.COPPER_BLOCK) || s.is(Blocks.EXPOSED_COPPER)
                || s.is(Blocks.WEATHERED_COPPER) || s.is(Blocks.OXIDIZED_COPPER)
                || s.is(Blocks.WAXED_COPPER_BLOCK) || s.is(Blocks.WAXED_EXPOSED_COPPER)
                || s.is(Blocks.WAXED_WEATHERED_COPPER) || s.is(Blocks.WAXED_OXIDIZED_COPPER);
    }

    /** Сколько тиков кирка ломает блок: железо и золото 5 сек, медь 4 сек, алмаз 15 сек, остальное сразу. */
    private static int breakTicks(BlockState s) {
        if (s.is(Blocks.IRON_BLOCK) || s.is(Blocks.GOLD_BLOCK)) {
            return 5 * 20;
        }
        if (isCopper(s)) {
            return 4 * 20;
        }
        if (s.is(Blocks.DIAMOND_BLOCK)) {
            return 15 * 20;
        }
        return 0;
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        if (target == null || !target.isAlive() || used()) {
            return false;
        }
        if (mob.distanceToSqr(target) > 32.0D * 32.0D) {
            return false;
        }
        if (--cooldown > 0) {
            return false;
        }
        cooldown = 10;

        // Если путь к игроку есть, ломать ничего не надо
        var path = mob.getNavigation().createPath(target, 0);
        if (path != null && path.canReach()) {
            return false;
        }

        BlockHitResult hit = mob.level().clip(new ClipContext(mob.getEyePosition(), target.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        if (hit.getType() != HitResult.Type.BLOCK || !canBreak(mob.level().getBlockState(hit.getBlockPos()))) {
            return false;
        }
        wall = hit.getBlockPos();
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return wall != null && !used() && ticks < 200 + mineTotal
                && mob.getTarget() != null && mob.getTarget().isAlive();
    }

    @Override
    public void start() {
        ticks = 0;
        mined = 0;
        mineTotal = 0;
    }

    @Override
    public void stop() {
        clearCracks();
        wall = null;
    }

    /** Убираем трещины на блоке, который ломали. */
    private void clearCracks() {
        if (wall != null && mined > 0) {
            mob.level().destroyBlockProgress(mob.getId(), wall, -1);
        }
        mined = 0;
    }

    @Override
    public void tick() {
        ticks++;
        Vec3 center = Vec3.atCenterOf(wall);
        mob.getLookControl().setLookAt(center.x, center.y, center.z);

        double dx = center.x - mob.getX();
        double dz = center.z - mob.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        if (horizontal > (mined > 0 ? 2.6D : 2.0D)) {
            clearCracks();
            if (ticks % 10 == 1) {
                Vec3 dir = new Vec3(dx, 0.0D, dz).normalize();
                Vec3 approach = new Vec3(center.x - dir.x * 1.2D, mob.getY(), center.z - dir.z * 1.2D);
                mob.getNavigation().moveTo(approach.x, approach.y, approach.z, 1.0D);
            }
            return;
        }

        // Рядом со стеной: ломаем ровно ОДИН блок (дверь считается за один блок)
        Level level = mob.level();
        BlockPos target = wall;
        BlockState state = level.getBlockState(target);
        if (!canBreak(state)) {
            clearCracks();
            wall = null;
            return;
        }

        // Блоки железа, золота, меди и алмаза ломаются не сразу: стоит и бьёт, на блоке появляются трещины
        int need = breakTicks(state);
        if (need > 0 && mined < need) {
            mineTotal = need;
            mined++;
            if (mined % 10 == 1) {
                mob.swing(InteractionHand.MAIN_HAND);
            }
            if (mined % 4 == 1) {
                level.playSound(null, target, state.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.6F, 0.8F);
            }
            level.destroyBlockProgress(mob.getId(), target, Math.min(9, mined * 10 / need));
            return;
        }

        if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            target = target.below();
        }
        clearCracks();
        level.destroyBlock(target, true, mob);
        mob.swing(InteractionHand.MAIN_HAND);
        mob.getPersistentData().putBoolean(TAG_USED, true);
        wall = null;
    }
}
