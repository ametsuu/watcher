package com.example.watcher;

import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntitySign;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public class EntityWatcher extends EntityCreature {
    private static final int MESSAGES = 5;
    private int age;
    private int seen;
    private boolean signPlaced;

    public EntityWatcher(World world) {
        super(world);
        setSize(0.6F, 1.95F);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(1, new EntityAIWatchClosest(this, EntityPlayer.class, 96F, 1.0F));
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || isDead) return;
        if (++age > 20 * 60) { vanish(); return; }

        EntityPlayer p = world.getClosestPlayerToEntity(this, 128);
        if (p == null) return;
        if (!signPlaced && age > 10) signPlaced = placeSign(p);
        if (age < 100) return;

        Vec3d toMe = new Vec3d(posX - p.posX,
                posY + getEyeHeight() - p.posY - p.getEyeHeight(),
                posZ - p.posZ).normalize();
        boolean looking = p.getLook(1.0F).dotProduct(toMe) > 0.97 && p.canEntityBeSeen(this);
        if (looking) seen++;
        if (seen > 30 || getDistance(p) < 12) vanish();
    }

    private boolean placeSign(EntityPlayer p) {
        for (int i = 0; i < 20; i++) {
            BlockPos base = new BlockPos(this).add(rand.nextInt(5) - 2, 0, rand.nextInt(5) - 2);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos pos = base.up(dy);
                IBlockState old = world.getBlockState(pos);
                if (old.getMaterial().isLiquid() || !old.getBlock().isReplaceable(world, pos)
                        || !world.isSideSolid(pos.down(), EnumFacing.UP)) continue;

                double yaw = Math.atan2(p.posZ - pos.getZ() - 0.5, p.posX - pos.getX() - 0.5) * 180 / Math.PI - 90;
                int rotation = MathHelper.floor(yaw * 16 / 360 + 0.5) & 15;
                world.setBlockState(pos, Blocks.STANDING_SIGN.getDefaultState()
                        .withProperty(BlockStandingSign.ROTATION, rotation), 3);

                TileEntity te = world.getTileEntity(pos);
                if (te instanceof TileEntitySign) {
                    TileEntitySign sign = (TileEntitySign) te;
                    int msg = rand.nextInt(MESSAGES);
                    for (int line = 0; line < 4; line++) {
                        sign.signText[line] = new TextComponentTranslation("sign.watcher." + msg + "." + line);
                    }
                    sign.markDirty();
                    IBlockState state = world.getBlockState(pos);
                    world.notifyBlockUpdate(pos, state, state, 3);
                }
                return true;
            }
        }
        return false;
    }

    private void vanish() {
        ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE,
                posX, posY + 1, posZ, 40, 0.3, 0.8, 0.3, 0.02);
        world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_ENDERMEN_TELEPORT,
                SoundCategory.HOSTILE, 1.0F, 0.5F);
        setDead();
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source == DamageSource.OUT_OF_WORLD) return super.attackEntityFrom(source, amount);
        if (!world.isRemote && !isDead) vanish();
        return false;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("WatcherAge", age);
        tag.setBoolean("SignPlaced", signPlaced);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        age = tag.getInteger("WatcherAge");
        signPlaced = tag.getBoolean("SignPlaced");
    }
}
