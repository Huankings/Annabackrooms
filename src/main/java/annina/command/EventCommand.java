package annina.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.text.Text;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import annina.cca_stuff.InitializeComponents;
import annina.cca_stuff.WorldEvents;
import annina.init.BackroomsLevels;
import annina.world.events.AbstractEvent;
import annina.world.events.StationBlackout;
import annina.world.events.InteriorAmbience;
import annina.world.levels.custom.InteriorLevel;
import annina.world.events.infinite_grass.InfiniteGrassAmbience;
import annina.world.events.generic.lights.LightLevelBlackout;
import annina.world.events.generic.lights.LightLevelFlicker;
import annina.world.events.level0.Level0IntercomBasic;
import annina.world.events.level0.Level0Music;
import annina.world.events.level1.Level1Ambience;
import annina.world.events.level1.Level1Blackout;
import annina.world.events.level2.Level2Warp;
import annina.world.events.level2.Level2Ambience;
import annina.world.events.poolrooms.PoolroomsAmbience;
import annina.world.events.poolrooms.PoolroomsSunset;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.world.World;

public class EventCommand {
    private static final SimpleCommandExceptionType FLICKER_BLACKOUT_EXCEPTION = new SimpleCommandExceptionType(Text.translatable("commands.annina.event.light"));
    private static final SimpleCommandExceptionType ONLY_LEVEL0_EXCEPTION = new SimpleCommandExceptionType(Text.translatable("commands.annina.event.level0"));
    private static final SimpleCommandExceptionType AMBIENCE_EXCEPTION = new SimpleCommandExceptionType(Text.translatable("commands.annina.event.ambience"));
    private static final SimpleCommandExceptionType WARP_EXCEPTION = new SimpleCommandExceptionType(Text.translatable("commands.annina.event.level2"));
    private static final SimpleCommandExceptionType SUNSET_EXCEPTION = new SimpleCommandExceptionType(Text.translatable("commands.annina.event.poolrooms"));

    public static void register(CommandDispatcher<ServerCommandSource> serverCommandSourceCommandDispatcher, CommandRegistryAccess commandRegistryAccess, CommandManager.RegistrationEnvironment registrationEnvironment) {
        serverCommandSourceCommandDispatcher.register(
                CommandManager.literal("backroomsevent")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("flicker")
                                .executes(context -> doFlicker(
                                                context.getSource()
                                        )
                                )
                        )
                        .then(CommandManager.literal("blackout")
                                .executes(context -> doBlackout(
                                                context.getSource()
                                        )
                                )
                        )
                        .then(CommandManager.literal("intercom")
                                .executes(context -> doIntercom(
                                                context.getSource()
                                        )
                                )
                        )
                        .then(CommandManager.literal("music")
                                .executes(context -> doMusic(
                                                context.getSource()
                                        )
                                )
                        )
                        .then(CommandManager.literal("ambience")
                                .executes(context -> doAmbience(
                                                context.getSource()
                                        )
                                )
                        )
                        .then(CommandManager.literal("warp")
                                .executes(context -> doWarp(
                                                context.getSource()
                                        )
                                )
                        )
                        .then(CommandManager.literal("sunset")
                                .executes(context -> doSunset(
                                                context.getSource()
                                        )
                                )
                        )
        );
    }

    private static int doFlicker(ServerCommandSource source) throws CommandSyntaxException {
        World world = source.getWorld();
        RegistryKey<World> registryKey = world.getRegistryKey();
        WorldEvents events = InitializeComponents.EVENTS.get(world);

        if (registryKey == BackroomsLevels.LEVEL3_WORLD_KEY || registryKey == BackroomsLevels.LEVEL0_WORLD_KEY) {
            LightLevelFlicker flicker = new LightLevelFlicker();
            setEvent(events, world, flicker);
            return 1;
        } else if (registryKey == BackroomsLevels.LEVEL1_WORLD_KEY) {
            LightLevelFlicker flicker = new LightLevelFlicker();
            setEvent(events, world, flicker);


            return 1;
        } else if (registryKey == BackroomsLevels.LEVEL324_WORLD_KEY) {
            LightLevelFlicker flicker = new LightLevelFlicker();
            setEvent(events, world, flicker);


            return 1;
        }

        throw FLICKER_BLACKOUT_EXCEPTION.create();
    }

    private static int doBlackout(ServerCommandSource source) throws CommandSyntaxException {
        World world = source.getWorld();
        RegistryKey<World> registryKey = world.getRegistryKey();
        WorldEvents events = InitializeComponents.EVENTS.get(world);

        if (registryKey == BackroomsLevels.LEVEL3_WORLD_KEY) {
            setEvent(events, world, new StationBlackout());
            return 1;
        } else if (registryKey == BackroomsLevels.LEVEL0_WORLD_KEY) {
            LightLevelBlackout blackout = new LightLevelBlackout();
            setEvent(events, world, blackout);

            return 1;
        } else if (registryKey == BackroomsLevels.LEVEL1_WORLD_KEY) {
            Level1Blackout blackout = new Level1Blackout();
            setEvent(events, world, blackout);

            return 1;
        }

        throw FLICKER_BLACKOUT_EXCEPTION.create();
    }

    private static int doIntercom(ServerCommandSource source) throws CommandSyntaxException {
        World world = source.getWorld();
        RegistryKey<World> registryKey = world.getRegistryKey();
        WorldEvents events = InitializeComponents.EVENTS.get(world);

        if (registryKey == BackroomsLevels.LEVEL0_WORLD_KEY) {
            Level0IntercomBasic intercom = new Level0IntercomBasic();
            setEvent(events, world, intercom);
            return 1;
        }

        throw ONLY_LEVEL0_EXCEPTION.create();
    }

    private static int doMusic(ServerCommandSource source) throws CommandSyntaxException {
        World world = source.getWorld();
        RegistryKey<World> registryKey = world.getRegistryKey();
        WorldEvents events = InitializeComponents.EVENTS.get(world);

        if (registryKey == BackroomsLevels.LEVEL0_WORLD_KEY) {
            Level0Music music = new Level0Music();
            setEvent(events, world, music);
            return 1;
        }

        throw ONLY_LEVEL0_EXCEPTION.create();
    }

    private static int doAmbience(ServerCommandSource source) throws CommandSyntaxException {
        World world = source.getWorld();
        RegistryKey<World> registryKey = world.getRegistryKey();
        WorldEvents events = InitializeComponents.EVENTS.get(world);

        if (BackroomsLevels.getLevel(world).orElse(null) instanceof InteriorLevel) {
            setEvent(events, world, new InteriorAmbience());
            return 1;
        } else if (registryKey == BackroomsLevels.POOLROOMS_WORLD_KEY) {
            PoolroomsAmbience ambience = new PoolroomsAmbience();
            setEvent(events, world, ambience);
            return 1;
        } else if (registryKey == BackroomsLevels.LEVEL1_WORLD_KEY) {
            Level1Ambience ambience = new Level1Ambience();
            setEvent(events, world, ambience);

            return 1;
        } else if (registryKey == BackroomsLevels.LEVEL2_WORLD_KEY) {
            Level2Ambience ambience = new Level2Ambience();
            setEvent(events, world, ambience);

            return 1;
        } else if (registryKey == BackroomsLevels.INFINITE_FIELD_WORLD_KEY) {
            InfiniteGrassAmbience ambience = new InfiniteGrassAmbience();
            setEvent(events, world, ambience);

            return 1;
        }

        throw AMBIENCE_EXCEPTION.create();
    }

    private static int doWarp(ServerCommandSource source) throws CommandSyntaxException {
        World world = source.getWorld();
        RegistryKey<World> registryKey = world.getRegistryKey();
        WorldEvents events = InitializeComponents.EVENTS.get(world);

        if (registryKey == BackroomsLevels.LEVEL2_WORLD_KEY) {
            Level2Warp warp = new Level2Warp();
            setEvent(events, world, warp);
            return 1;
        }

        throw WARP_EXCEPTION.create();
    }

    private static int doSunset(ServerCommandSource source) throws CommandSyntaxException {
        World world = source.getWorld();
        RegistryKey<World> registryKey = world.getRegistryKey();
        WorldEvents events = InitializeComponents.EVENTS.get(world);

        if (registryKey == BackroomsLevels.POOLROOMS_WORLD_KEY) {
            PoolroomsSunset sunset = new PoolroomsSunset();
            setEvent(events, world, sunset);
            return 1;
        }

        throw SUNSET_EXCEPTION.create();
    }

    private static void setEvent(WorldEvents events, World world, AbstractEvent activeEvent) {
        if (events.getActiveEvent() != null) {
            events.getActiveEvent().finish(world);
        }
        events.setActiveEvent(activeEvent);
        activeEvent.init(world);
        events.ticks = 0;
    }

}
