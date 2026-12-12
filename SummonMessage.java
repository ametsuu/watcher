package com.example.watcher;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

public class SummonMessage implements IMessage {
    private boolean behind;

    public SummonMessage() {}

    public SummonMessage(boolean behind) {
        this.behind = behind;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        behind = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(behind);
    }

    public static class Handler implements IMessageHandler<SummonMessage, IMessage> {
        @Override
        public IMessage onMessage(SummonMessage message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                if (message.behind) summonBehind(player);
                else summon(player);
            });
            return null;
        }
    }

    private static void summon(EntityPlayerMP p) {
        WorldServer w = p.getServerWorld();
        for (int i = 0; i < 80; i++) {
            // first try far away, then closer (forests, caves)
            double dist = i < 50 ? 28 + w.rand.nextInt(18) : 15 + w.rand.nextInt(13);
            double angle = Math.toRadians(p.rotationYaw + w.rand.nextDouble() * 50 - 25);
            BlockPos column = new BlockPos(p.posX - Math.sin(angle) * dist, p.posY,
                    p.posZ + Math.cos(angle) * dist);
            if (!w.isBlockLoaded(column)) continue;

            for (int dy = 15; dy >= -15; dy--) {
                BlockPos pos = column.up(dy);
                if (!w.isSideSolid(pos.down(), EnumFacing.UP) || !isFree(w, pos) || !isFree(w, pos.up())) continue;
                EntityWatcher watcher = new EntityWatcher(w);
                watcher.setPosition(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (!p.canEntityBeSeen(watcher)) continue;
                for (EntityWatcher old : w.getEntities(EntityWatcher.class, x -> true)) old.setDead();
                w.spawnEntity(watcher);
                return;
            }
        }
        p.sendStatusMessage(new TextComponentTranslation("msg.watcher.nospot"), true);
    }

    private static void summonBehind(EntityPlayerMP p) {
        WorldServer w = p.getServerWorld();
        EntityWatcher watcher = new EntityWatcher(w);
        if (findBehind(w, p, watcher) == null) {
            p.sendStatusMessage(new TextComponentTranslation("msg.watcher.nospot"), true);
            return;
        }
        for (EntityWatcher old : w.getEntities(EntityWatcher.class, x -> true)) old.setDead();
        watcher.stalk(p);
        w.spawnEntity(watcher);
    }

    /** Moves the watcher to a free spot behind the player, returns null if there is none. */
    static BlockPos findBehind(WorldServer w, EntityPlayer p, EntityWatcher watcher) {
        double oldX = watcher.posX, oldY = watcher.posY, oldZ = watcher.posZ;
        for (int i = 0; i < 60; i++) {
            double dist = 3 + w.rand.nextDouble() * 6;
            double angle = Math.toRadians(p.rotationYaw + 180 + w.rand.nextDouble() * 60 - 30);
            BlockPos column = new BlockPos(p.posX - Math.sin(angle) * dist, p.posY,
                    p.posZ + Math.cos(angle) * dist);
            if (!w.isBlockLoaded(column)) continue;

            for (int dy = 3; dy >= -5; dy--) {
                BlockPos pos = column.up(dy);
                if (!w.isSideSolid(pos.down(), EnumFacing.UP) || !isFree(w, pos) || !isFree(w, pos.up())) continue;
                watcher.setPosition(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                if (p.canEntityBeSeen(watcher)) return pos;
            }
        }
        watcher.setPosition(oldX, oldY, oldZ);
        return null;
    }

    private static boolean isFree(WorldServer w, BlockPos pos) {
        return !w.getBlockState(pos).getMaterial().blocksMovement()
                && !w.getBlockState(pos).getMaterial().isLiquid();
    }
}
