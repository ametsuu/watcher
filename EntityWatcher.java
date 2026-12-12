package com.example.watcher;

import net.minecraft.block.BlockStandingSign;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAISwimming;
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
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import java.util.UUID;

public class EntityWatcher extends EntityCreature {
    private static final int MESSAGES = 5;
    private int age;
    private int seen;
    private boolean signPlaced;
    // player being followed from behind, null for a normal watcher
    private UUID stalkTarget;

    private static final String[] PHRASES = {
            "I was in so much pain.",
            "I couldn't live with it.",
            "You have to be held accountable.",
            "How does it feel to live with that?",
            "You're an animal."
    };
    // player frozen in front of this watcher
    private UUID hauntTarget;
    private int hauntTicks;
    private String nick = "";

    public void haunt(EntityPlayer player) {
        hauntTarget = player.getUniqueID();
        setNoGravity(true);
        String symbols = "abcdefghkmnpqrstuvwxyzABCDEFGHKLMNPQRSTUVWXYZ0123456789#$%&@!?*";
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < 9; i++) name.append(symbols.charAt(rand.nextInt(symbols.length())));
        nick = name.toString();
    }

    private void speak() {
        EntityPlayer p = world.getPlayerEntityByUUID(hauntTarget);
        if (p == null || !p.isEntityAlive()) { setDead(); return; }
        hauntTicks++;
        int index = hauntTicks / 20 - 1;
        if (hauntTicks % 20 == 0 && index < PHRASES.length) {
            p.sendMessage(new TextComponentString("<" + nick + "> " + PHRASES[index]));
        }
        if (hauntTicks >= 140) vanish();
    }

    public void stalk(EntityPlayer player) {
        stalkTarget = player.getUniqueID();
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.3D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48.0D);
    }

    public EntityWatcher(World world) {
        super(world);
        setSize(0.6F, 1.95F);
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(1, new EntityAIWatchClosest(this, EntityPlayer.class, 96F, 1.0F));
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote || isDead) return;
        if (hauntTarget != null) { speak(); return; }
        if (stalkTarget != null) { follow(); return; }
        if (++age > 20 * 60) { vanish(); return; }

        EntityPlayer p = world.getClosestPlayerToEntity(this, 128);
        if (p == null) return;
        if (!signPlaced && age > 10) signPlaced = placeSign(p, "sign.watcher." + rand.nextInt(MESSAGES));
        if (age < 100) return;

        Vec3d toMe = new Vec3d(posX - p.posX,
                posY + getEyeHeight() - p.posY - p.getEyeHeight(),
                posZ - p.posZ).normalize();
        boolean looking = p.getLook(1.0F).dotProduct(toMe) > 0.97 && p.canEntityBeSeen(this);
        if (looking) seen++;
        if (seen > 30 || getDistance(p) < 12) vanish();
    }

    private void follow() {
        EntityPlayer p = world.getPlayerEntityByUUID(stalkTarget);
        if (p == null || !p.isEntityAlive()) { setDead(); return; }
        age++;

        double yaw = Math.toRadians(p.rotationYaw);
        double dx = posX - p.posX, dz = posZ - p.posZ;
        double flat = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        double dot = (-Math.sin(yaw) * dx + Math.cos(yaw) * dz) / flat;

        if (age > 10 && dot > 0.5 && p.canEntityBeSeen(this)) {
            // noticed: freeze for half a second, then disappear
            getNavigator().setPath(null, 0);
            if (++seen > 10) vanish();
            return;
        }

        float distance = getDistance(p);
        if (distance > 24 && age % 20 == 0) {
            BlockPos pos = SummonMessage.findBehind((WorldServer) world, p, this);
            if (pos != null) getNavigator().setPath(null, 0);
        } else if (distance < 3) {
            getNavigator().setPath(null, 0);
        } else if (age % 10 == 0) {
            getNavigator().tryMoveToEntityLiving(p, 1.0D);
        }
    }

    private boolean placeSign(EntityPlayer p, String key) {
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
                    for (int line = 0; line < 4; line++) {
                        sign.signText[line] = new TextComponentTranslation(key + "." + line);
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
        if (stalkTarget != null) {
            EntityPlayer p = world.getPlayerEntityByUUID(stalkTarget);
            if (p != null) placeSign(p, "sign.watcher.stalk");
        }
        ((WorldServer) world).spawnParticle(EnumParticleTypes.SMOKE_LARGE,
                posX, posY + 1, posZ, 40, 0.3, 0.8, 0.3, 0.02);
        world.playSound(null, posX, posY, posZ, SoundEvents.ENTITY_ENDERMEN_TELEPORT,
                SoundCategory.HOSTILE, 1.0F, 0.5F);
        setDead();
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source == DamageSource.OUT_OF_WORLD) return super.attackEntityFrom(source, amount);
        if (hauntTarget != null) return false;
        // a follower ignores falls, cactuses and so on
        if (stalkTarget != null && source.getTrueSource() == null) return false;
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
        if (stalkTarget != null) tag.setUniqueId("Stalk", stalkTarget);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        age = tag.getInteger("WatcherAge");
        signPlaced = tag.getBoolean("SignPlaced");
        if (tag.hasUniqueId("Stalk")) stalkTarget = tag.getUniqueId("Stalk");
    }
}
