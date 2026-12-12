package com.example.watcher;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.util.MouseHelper;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.MovementInput;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Client side: locks movement and camera and loops the glitch while the watcher exists. */
@Mod.EventBusSubscriber(modid = WatcherMod.ID, value = Side.CLIENT)
public class HauntClient {
    private static boolean active;
    private static boolean appeared;
    private static int entityId;
    private static int ticks;
    private static float yaw;
    private static float pitch;
    private static MouseHelper normalMouse;
    private static ISound sound;

    static void start(int id) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            stop();
            if (mc.player == null) return;
            active = true;
            appeared = false;
            entityId = id;
            ticks = 0;
            yaw = mc.player.rotationYaw;
            pitch = mc.player.rotationPitch;
            normalMouse = mc.mouseHelper;
            mc.mouseHelper = new MouseHelper() {
                @Override
                public void mouseXYChange() {
                    super.mouseXYChange();
                    deltaX = 0;
                    deltaY = 0;
                }
            };
            sound = new PositionedSound(WatcherMod.GLITCH, SoundCategory.HOSTILE) {
                {
                    repeat = true;
                    repeatDelay = 0;
                    attenuationType = ISound.AttenuationType.NONE;
                }
            };
            mc.getSoundHandler().playSound(sound);
        });
    }

    private static void stop() {
        if (!active) return;
        active = false;
        Minecraft mc = Minecraft.getMinecraft();
        mc.mouseHelper = normalMouse;
        mc.getSoundHandler().stopSound(sound);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!active || e.phase != TickEvent.Phase.START || mc.isGamePaused()) return;
        EntityPlayerSP p = mc.player;
        // the time limit is a safety net so the player can never stay frozen
        if (mc.world == null || p == null || !p.isEntityAlive() || ++ticks > 300) {
            stop();
            return;
        }
        Entity target = mc.world.getEntityByID(entityId);
        if (target == null || target.isDead) {
            if (appeared || ticks > 40) stop();
        } else if (!appeared) {
            appeared = true;
            double dx = target.posX - p.posX;
            double dy = target.posY + target.getEyeHeight() - p.posY - p.getEyeHeight();
            double dz = target.posZ - p.posZ;
            yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90;
            pitch = (float) -(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
        }
        if (!active) return;
        p.rotationYaw = p.prevRotationYaw = p.rotationYawHead = yaw;
        p.rotationPitch = p.prevRotationPitch = pitch;
        p.motionX = 0;
        p.motionZ = 0;
        if (p.capabilities.isFlying) p.motionY = 0;
    }

    @SubscribeEvent
    public static void blockMovement(InputUpdateEvent e) {
        if (!active) return;
        MovementInput input = e.getMovementInput();
        input.moveForward = 0;
        input.moveStrafe = 0;
        input.jump = false;
        input.sneak = false;
    }

    @SubscribeEvent
    public static void blockMouse(MouseEvent e) {
        if (active) e.setCanceled(true);
    }
}
