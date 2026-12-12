package com.example.watcher;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import org.lwjgl.input.Keyboard;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;
import net.minecraftforge.fml.relauncher.Side;

@Mod(modid = WatcherMod.ID, name = "The Watcher", version = "1.0", acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = WatcherMod.ID)
public class WatcherMod {
    public static final String ID = "watcher";
    // average delay in ticks (20 ticks = 1 sec). 8400 = about 7 minutes
    private static final int SPAWN_CHANCE = 8400;

    public static final SimpleNetworkWrapper NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel(ID);

    public static final SoundEvent GLITCH = new SoundEvent(new ResourceLocation(ID, "glitch"))
            .setRegistryName(new ResourceLocation(ID, "glitch"));

    @SubscribeEvent
    public static void registerSound(RegistryEvent.Register<SoundEvent> e) {
        e.getRegistry().register(GLITCH);
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        NETWORK.registerMessage(SummonMessage.Handler.class, SummonMessage.class, 0, Side.SERVER);
        NETWORK.registerMessage(HauntMessage.Handler.class, HauntMessage.class, 1, Side.CLIENT);
    }

    @SubscribeEvent
    public static void registerEntity(RegistryEvent.Register<EntityEntry> e) {
        e.getRegistry().register(EntityEntryBuilder.create()
                .entity(EntityWatcher.class)
                .id(new ResourceLocation(ID, "watcher"), 0)
                .name(ID + ".watcher")
                .tracker(96, 3, true)
                .egg(0x151515, 0xEEEEEE)
                .build());
    }

    @SubscribeEvent
    public static void randomSpawn(TickEvent.PlayerTickEvent e) {
        EntityPlayer p = e.player;
        World w = p.world;
        if (e.phase != TickEvent.Phase.END || w.isRemote || p.isSpectator()) return;
        if (w.provider.getDimension() != 0 || w.rand.nextInt(SPAWN_CHANCE) != 0) return;
        if (!w.getEntities(EntityWatcher.class, x -> true).isEmpty()) return;

        for (int i = 0; i < 10; i++) {
            double angle = w.rand.nextDouble() * Math.PI * 2;
            double dist = 30 + w.rand.nextInt(20);
            BlockPos column = new BlockPos(p.posX + Math.cos(angle) * dist, p.posY, p.posZ + Math.sin(angle) * dist);
            if (!w.isBlockLoaded(column)) continue;
            BlockPos pos = w.getTopSolidOrLiquidBlock(column);
            if (w.getBlockState(pos).getMaterial().isLiquid()
                    || w.getBlockState(pos.down()).getMaterial().isLiquid()) continue;
            EntityWatcher watcher = new EntityWatcher(w);
            watcher.setPosition(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            w.spawnEntity(watcher);
            return;
        }
    }

    @Mod.EventBusSubscriber(modid = ID, value = Side.CLIENT)
    public static class Client {
        private static final KeyBinding SUMMON =
                new KeyBinding("key.watcher.summon", Keyboard.KEY_G, "key.categories.watcher");

        private static final KeyBinding STALK =
                new KeyBinding("key.watcher.stalk", Keyboard.KEY_HOME, "key.categories.watcher");

        private static final KeyBinding HAUNT =
                new KeyBinding("key.watcher.haunt", Keyboard.KEY_INSERT, "key.categories.watcher");

        @SubscribeEvent
        public static void onKey(InputEvent.KeyInputEvent e) {
            if (SUMMON.isPressed()) NETWORK.sendToServer(new SummonMessage(0));
            if (STALK.isPressed()) NETWORK.sendToServer(new SummonMessage(1));
            if (HAUNT.isPressed()) NETWORK.sendToServer(new SummonMessage(2));
        }

        @SubscribeEvent
        public static void registerRender(ModelRegistryEvent e) {
            RenderingRegistry.registerEntityRenderingHandler(EntityWatcher.class, RenderWatcher::new);
            ClientRegistry.registerKeyBinding(SUMMON);
            ClientRegistry.registerKeyBinding(STALK);
            ClientRegistry.registerKeyBinding(HAUNT);
        }
    }
}
