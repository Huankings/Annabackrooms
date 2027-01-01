package annina.cca_stuff;

import annina.block.custom.FixtureBlock;
import annina.init.BackroomsLevels;
import annina.init.InteriorBlocks.Kind;
import annina.init.ModDamageTypes;
import annina.init.ModItems;
import annina.init.ModSounds;
import annina.item.custom.ExplorationGear.Tool;
import annina.world.generation.chunk_generator.Level6ChunkGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

import static annina.world.generation.chunk_generator.Level7ChunkGenerator.*;

/**
 * 个人探险状态附着在 PlayerComponent 上。健康、耗材、装备授予和门槛移动一律在服务端结算。
 * 客户端只取当前灯光档位，领用记录只写存档，绝不把物品数据附加到体力同步中。
 */
public final class DeepExploration {
    private int elapsed, warm, cold, pulse, reel, lastAir, thresholdDelay, notice;
    private boolean returnLine;
    private int audible;
    private Vec3d previousPos;

    public boolean moving() { return audible > 0; }
    private int lampTicks, reserve, lampMode;
    private int stockFlags;
    private Zone lastZone;
    private final CaveExposure cave = new CaveExposure();

    public void reset() {
        elapsed = warm = cold = pulse = reel = thresholdDelay = notice = 0;
        lastAir = 300;
        lastZone = null;
        returnLine = false;
        audible = 0;
        previousPos = null;
        lampTicks = reserve = lampMode = 0;
        cave.clear();
    }

    public void newExpedition() { stockFlags = 0; }
    public void readPersistent(NbtCompound nbt) { stockFlags = nbt.getInt("expeditionKits") & 3; }
    public void writePersistent(NbtCompound nbt) {
        if (stockFlags != 0) nbt.putInt("expeditionKits", stockFlags);
    }

    public void readDisplay(NbtCompound nbt) { lampMode = nbt.getByte("caveLight"); }
    public void writeDisplay(NbtCompound nbt) {
        if (lampMode != 0) nbt.putByte("caveLight", (byte) lampMode);
    }

    public boolean emittingPulse() { return pulse > 0; }
    public boolean canSwitchOn() { return lampMode != -1; }
    public boolean xenon() { return lampMode > 0; }

    public void drink() {
        cave.drink();
        cold = Math.max(0, cold - 200);
    }

    static void hint(ServerPlayerEntity player, String id, Object... args) {
        player.sendMessage(Text.translatable("spb-revamped.deep." + id, args), true);
    }

    /** 快捷键由每位玩家的客户端解析，不从服务器猜测左右键，避免反向绑定的创造玩家误拆出口。 */
    private static Text useKey() { return Text.keybind("key.use"); }

    static void sound(ServerPlayerEntity player, SoundEvent event, Vec3d point, float volume, float pitch) {
        // 用原版定点声音包只发给听者；同一条走廊中两名玩家的幻听和导航不会串音。
        player.networkHandler.sendPacket(new PlaySoundS2CPacket(Registries.SOUND_EVENT.getEntry(event),
                SoundCategory.AMBIENT, point.x, point.y, point.z, volume, pitch, player.getRandom().nextLong()));
    }

    public void tick(ServerPlayerEntity player, PlayerComponent component) {
        if (player.isSpectator()) return;
        // 原版服务端不会持续保留客户端的行走速度。只比较本玩家相邻 tick 的坐标，不取麦克风输入。
        // 生物按四到五刻错峰感知，短促脚步保留六刻，瞬间调试传送绝不能当作普通行走。
        double step = previousPos == null ? 0 : player.squaredDistanceTo(previousPos);
        if (step > .001 && step < 2.25 && (!player.isSneaking() || player.isTouchingWater())) audible = 6;
        else if (audible > 0) audible--;
        previousPos = player.getPos();
        elapsed++;
        if (warm > 0) warm--;
        if (notice > 0) notice--;
        if (thresholdDelay > 0) thresholdDelay--;
        var key = player.getWorld().getRegistryKey();
        if (key == BackroomsLevels.LEVEL6_WORLD_KEY) {
            component.setFlashLightOn(false);
            blind(player);
        } else if (key == BackroomsLevels.LEVEL7_WORLD_KEY) {
            sea(player);
        } else if (key == BackroomsLevels.LEVEL8_WORLD_KEY) {
            lamp(player, component);
            cave.tick(player, component, elapsed, warm > 0);
        }
    }

    private void lamp(ServerPlayerEntity p, PlayerComponent state) {
        int previous = lampMode;
        if (reserve > 0) reserve--;
        if (p.isCreative()) lampTicks = 0;
        else if (lampTicks < 0) lampTicks++;
        else if (state.isFlashLightOn() && reserve <= 0) {
            if (++lampTicks >= 1800) {
                state.setFlashLightOn(false);
                lampTicks = -180;
                hint(p, "discharged");
            } else if (lampTicks == 1600) hint(p, "battery");
        } else lampTicks = Math.max(0, lampTicks - 3);
        lampMode = lampTicks < 0 ? -1 : reserve > 0 ? 1 : 0;
        if (previous != lampMode) {
            if (previous < 0 && lampMode == 0) hint(p, "charged", Text.keybind("key.spb-revamped.toggle_flashlight"));
            state.sync();
        }
    }

    /** 八方位相对于玩家当前视线。听障玩家可直接按文字转向，禁用录像滤镜不会更改提示。 */
    private static Text direction(ServerPlayerEntity player, Vec3d delta) {
        double yaw = Math.toDegrees(Math.atan2(-delta.x, delta.z));
        int index = Math.floorMod((int) Math.round(MathHelper.wrapDegrees(yaw - player.getYaw()) / 45), 8);
        return Text.translatable("spb-revamped.deep.bearing." + index);
    }

    private void blind(ServerPlayerEntity player) {
        if (elapsed == 25 || elapsed % 680 == 0 && !player.isSneaking()) {
            hint(player, "touch");
        }
        boolean back = player.isSneaking() && player.getPitch() > 48;
        var at = player.getBlockPos();
        if (elapsed % 8 == 0) {
            var towards = Level6ChunkGenerator.listen(player.getServerWorld(), at, back);
            if (towards != null) {
                var delta = towards.towards().subtract(player.getEyePos());
                int n = towards.distance();
                if (n <= 1) {
                    doorHint(player, towards);
                } else if (player.isSneaking()) {
                    hint(player, back ? "valve" : "waves", direction(player, delta), n);
                } else if (elapsed % 80 == 0 && player.horizontalCollision) {
                    hint(player, "wall");
                }
                if (elapsed % 56 == 0 && (player.isSneaking() || n <= 30)) {
                    float strength = (float) MathHelper.clamp(.52 - n * .002, .18, .52);
                    sound(player, back ? ModSounds.VALVE_ECHO : ModSounds.SURF_TRACE,
                            player.getEyePos().add(delta.normalize().multiply(3)), strength, .92f);
                }
            }
        }
        // 两扇门在不同端点。摸到 V 门时无需一直低头，否则抬头瞄准门板会丢掉回程提示。
        if (!back && elapsed % 8 == 0) {
            var pipe = Level6ChunkGenerator.listen(player.getServerWorld(), at, true);
            if (pipe != null && pipe.distance() <= 1)
                doorHint(player, pipe);
        }
        // 先留出一分钟静默，再逐渐增加错觉。幻听不会召唤实体、造成伤害或改变真实出口。
        if (elapsed >= 1200 && elapsed % 171 == 0) {
            int style = player.getRandom().nextInt(elapsed >= 4800 ? 3 : elapsed >= 2400 ? 2 : 1);
            var fake = switch (style) {
                case 0 -> ModSounds.BLIND_BREATH;
                case 1 -> ModSounds.FALSE_STEPS;
                default -> ModSounds.AIR_WHISPER;
            };
            sound(player, fake, player.getEyePos().subtract(player.getRotationVec(1).multiply(2)), .34f,
                    .78f + player.getRandom().nextFloat() * .25f);
        }
    }

    private static void doorHint(ServerPlayerEntity p, annina.world.generation.chunk_generator.DarkMaze.Hint hint) {
        // 导航图描述原始通路。若管理员已拆除门板，抵达时要反映真实世界，不能继续提示点击空墙。
        var state = p.getWorld().getBlockState(BlockPos.ofFloored(hint.towards()));
        Kind expected = hint.boiler() ? Kind.TO_HOTEL : Kind.TO_SEA;
        if (!(state.getBlock() instanceof FixtureBlock door) || door.kind() != expected) {
            p.sendMessage(Text.translatable("spb-revamped.door.unavailable"), true);
            return;
        }
        hint(p, hint.boiler() ? "touch_v" : "touch_wave",
                direction(p, hint.towards().subtract(p.getEyePos())), useKey());
    }

    private void sea(ServerPlayerEntity p) {
        var w = p.getServerWorld();
        // 这是同维度内的个人重力切换，不建立过层任务，不移动其他人。进门、回梯都有防回弹时间。
        if (p.getY() > 180) {
            if (elapsed == 28 || elapsed % 400 == 0) hint(p, "base");
            if (thresholdDelay == 0 && Math.abs(p.getX()) < 1 && p.getZ() <= 1.62 && p.getZ() >= .8
                    && p.getY() >= ROOM && p.getY() < ROOM + 2.5) {
                p.teleport(w, .5, 164.45, .5, 0, 58);
                p.setVelocity(0, -.10, 0);
                p.velocityModified = true;
                p.fallDistance = 0;
                thresholdDelay = 22;
                hint(p, "fall");
            }
            cold = Math.max(0, cold - 8);
            return;
        }
        if (thresholdDelay == 0 && p.getY() >= 163.55 && p.getBlockPos().getX() == ROPE_TOP.getX()
                && p.getBlockPos().getZ() == ROPE_TOP.getZ()) {
            p.teleport(w, -.5, ROOM, 2.8, 0, 0);
            p.setVelocity(Vec3d.ZERO);
            p.velocityModified = true;
            p.fallDistance = 0;
            thresholdDelay = 30;
            lastZone = null;
            reel = 0;
            hint(p, "dry");
            return;
        }

        if (pulse > 0 && --pulse % 20 == 0)
            w.spawnParticles(ParticleTypes.BUBBLE, p.getX(), p.getEyeY(), p.getZ(), 9, .7, .5, .7, .06);
        if (reel > 0) reel--;
        if (p.isSubmergedInWater()) {
            int air = p.getAir();
            Zone current = zone(p.getEyeY());
            if (lastAir > 120 && air <= 120 || lastAir > 60 && air <= 60) {
                notice = 40;
                hint(p, "breath", Math.max(0, air / 2));
                sound(p, ModSounds.DEPTH_CRACK, p.getEyePos(), .52f, 1.22f);
            } else if (current != lastZone) {
                notice = 36;
                if (current == Zone.MIDNIGHT) hint(p, "midnight", Text.keybind("key.spb-revamped.toggle_flashlight"));
                else hint(p, current.name().toLowerCase(Locale.ROOT));
            } else if (elapsed % 5 == 0 && air > 0 && notice <= 0) {
                Vec3d goal = returnLine && reel > 0 ? ROPE_TOP.toCenterPos()
                        : p.getY() <= MOUTH + 5 ? ARCH.toCenterPos() : CORD.toCenterPos();
                Vec3d to = goal.subtract(p.getEyePos());
                if (p.getPos().squaredDistanceTo(ARCH.toCenterPos()) < 18) hint(p, "arch", useKey());
                else if (reel > 0) hint(p, "line", direction(p, to), (int) Math.ceil(to.horizontalLength()), (int) Math.round(to.y));
                else if (air <= 40) hint(p, "breath", air / 2);
            }
            lastZone = current;
            lastAir = air;
            if (elapsed % 240 == 0 && current != Zone.DAYLIGHT)
                sound(p, ModSounds.DEPTH_CRACK, p.getEyePos().add(1, -4, 0), .35f, .76f);
        } else lastAir = p.getAir();

        if (p.isCreative()) return;
        boolean insulated = p.getEquippedStack(EquipmentSlot.CHEST).isOf(ModItems.CAVING_SUIT);
        if (p.isTouchingWater() && warm <= 0 && !insulated) {
            cold = Math.min(3000, cold + 1);
            if (cold == 2200) hint(p, "freezing");
            if (cold >= 2400 && elapsed % 100 == 0) {
                p.damage(ModDamageTypes.of(w, ModDamageTypes.HYPOTHERMIA), 1);
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0));
            }
        } else cold = Math.max(0, cold - 6);
    }

    public int activate(ServerPlayerEntity player, Tool tool) {
        switch (tool) {
            case PULSE -> {
                pulse = 80;
                player.getWorld().playSound(null, player.getBlockPos(), ModSounds.PULSE_ALARM, SoundCategory.PLAYERS, 1.25f, .92f);
                hint(player, "pulse");
                return 200;
            }
            case REEL -> {
                reel = 2400;
                returnLine = player.isSneaking();
                hint(player, returnLine ? "reel_up" : "reel_down");
                return 10;
            }
            case WARMER -> {
                warm = 1800;
                cold = 0;
                hint(player, "warm");
                return 100;
            }
            case XENON -> {
                reserve = 1200;
                lampTicks = 0;
                lamp(player, InitializeComponents.PLAYER.get(player));
                hint(player, "xenon");
                return 60;
            }
            default -> { return 0; }
        }
    }

    private static void issue(ServerPlayerEntity player, Item item, int amount) {
        if (!player.getInventory().contains(stack -> stack.isOf(item)))
            player.getInventory().offerOrDrop(new ItemStack(item, amount));
    }

    public void use(ServerPlayerEntity p, BlockPos root, Kind kind) {
        var world = p.getServerWorld();
        var state = InitializeComponents.PLAYER.get(p);
        if (state.currentTransition != null || state.hasBeenCaptured()) return;
        if (world.getRegistryKey() == BackroomsLevels.LEVEL6_WORLD_KEY && kind == Kind.SWITCH_PLATE) {
            sound(p, SoundEvents.BLOCK_LEVER_CLICK, root.toCenterPos(), .45f, .6f);
            hint(p, "switch");
            elapsed = Math.max(1250, elapsed);
        } else if (world.getRegistryKey() == BackroomsLevels.LEVEL7_WORLD_KEY && kind == Kind.DIVING_KIT) {
            // 每人独立领取，防止第一人拿完全队的声音道具。存档记录领取位，换层、重登都不刷新。
            if ((stockFlags & 1) != 0) { hint(p, "issued"); return; }
            stockFlags |= 1;
            issue(p, ModItems.PULSE_BEACON, 1);
            issue(p, ModItems.DIVE_REEL, 1);
            issue(p, ModItems.HAND_WARMER, 2);
            issue(p, ModItems.CAVING_SUIT, 1);
            hint(p, "kit", useKey());
        } else if (world.getRegistryKey() == BackroomsLevels.LEVEL8_WORLD_KEY) {
            switch (kind) {
                case CAMP_KIT -> {
                    if ((stockFlags & 2) != 0) { hint(p, "issued"); return; }
                    stockFlags |= 2;
                    issue(p, ModItems.RESPIRATOR, 1);
                    issue(p, ModItems.CAVE_BEACON, 6);
                    issue(p, ModItems.FIELD_PACK, 1);
                    issue(p, ModItems.XENON_MARBLE, 2);
                    hint(p, "camp");
                }
                case RADIO -> {
                    hint(p, "radio");
                    sound(p, ModSounds.VALVE_ECHO, root.toCenterPos(), .36f, 1.6f);
                }
                case MARKER -> {
                    if (world.canPlayerModifyAt(p, root) && world.removeBlock(root, false) && !p.isCreative())
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.CAVE_BEACON));
                }
                case XENON_VEIN -> {
                    // 根和末端一起移除，先核对上下文再扣库存。玩家同时点击两端也只能产出一份。
                    var lower = world.getBlockState(root);
                    var other = root.offset(lower.get(FixtureBlock.FACING));
                    var end = world.getBlockState(other);
                    if (end.getBlock() != lower.getBlock() || end.get(FixtureBlock.FACING) != lower.get(FixtureBlock.FACING)
                            || !((FixtureBlock) end.getBlock()).root(other, end).equals(root)) return;
                    if (world.setBlockState(root, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL)) {
                        world.removeBlock(other, false);
                        p.getInventory().offerOrDrop(new ItemStack(ModItems.XENON_MARBLE, 2));
                    }
                }
                default -> {}
            }
        }
    }
}
