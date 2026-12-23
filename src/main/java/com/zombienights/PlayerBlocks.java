package com.zombienights;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Запоминает, какие блоки в Верхнем мире поставил игрок. Динамит динамитчика ломает только их.
 * Список хранится в файле zombienights_player_blocks.dat в папке мира.
 */
@Mod.EventBusSubscriber(modid = ZombieNights.MODID)
public final class PlayerBlocks {

    private static final LongOpenHashSet BLOCKS = new LongOpenHashSet();
    private static boolean dirty;

    private PlayerBlocks() {
    }

    public static boolean contains(BlockPos pos) {
        return BLOCKS.contains(pos.asLong());
    }

    public static void remove(BlockPos pos) {
        if (BLOCKS.remove(pos.asLong())) {
            dirty = true;
        }
    }

    private static boolean isOverworld(Object level) {
        return level instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD;
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player && isOverworld(event.getLevel())) {
            BLOCKS.add(event.getPos().asLong());
            dirty = true;
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (isOverworld(event.getLevel())) {
            remove(event.getPos());
        }
    }

    private static Path file(ServerLevel level) {
        return level.getServer().getWorldPath(LevelResource.ROOT).resolve("zombienights_player_blocks.dat");
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        BLOCKS.clear();
        dirty = false;
        Path path = file(level);
        if (!Files.exists(path)) {
            return;
        }
        try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                BLOCKS.add(in.readLong());
            }
        } catch (IOException e) {
            // не получилось прочитать: начинаем с пустого списка
            BLOCKS.clear();
        }
    }

    @SubscribeEvent
    public static void onLevelSave(LevelEvent.Save event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !dirty) {
            return;
        }
        long[] data = BLOCKS.toLongArray();
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(file(level)))) {
            out.writeInt(data.length);
            for (long value : data) {
                out.writeLong(value);
            }
            dirty = false;
        } catch (IOException e) {
            // не получилось сохранить: попробуем при следующем сохранении мира
        }
    }
}
