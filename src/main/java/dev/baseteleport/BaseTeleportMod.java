package dev.baseteleport;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.Collections;
import java.util.List;

public class BaseTeleportMod implements ModInitializer {
    public static final String MOD_ID = "base_teleport";
    private static final BaseStore STORE = new BaseStore();

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> STORE.load(server));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> STORE.save());

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("savebase")
                    .then(CommandManager.argument("name", StringArgumentType.word())
                            .executes(ctx -> saveBase(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

            dispatcher.register(CommandManager.literal("gotobase")
                    .then(CommandManager.argument("name", StringArgumentType.word())
                            .executes(ctx -> gotoBase(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

            dispatcher.register(CommandManager.literal("baselist")
                    .executes(ctx -> baseList(ctx.getSource())));
        });
    }

    private static int saveBase(ServerCommandSource source, String name) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        BaseStore.Base base = new BaseStore.Base(
                player.getWorld().getRegistryKey().getValue().toString(),
                player.getX(), player.getY(), player.getZ(),
                player.getYaw(), player.getPitch());
        STORE.put(player.getUuid(), name, base);
        // sendFeedback with broadcastToOps=false: only the player who ran the command sees it
        source.sendFeedback(() -> Text.literal("Saved base"), false);
        return 1;
    }

    private static int gotoBase(ServerCommandSource source, String name) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        BaseStore.Base base = STORE.get(player.getUuid(), name);
        if (base == null) {
            source.sendError(Text.literal("No base named \"" + name + "\". Use /baselist to see yours."));
            return 0;
        }

        RegistryKey<World> key = RegistryKey.of(RegistryKeys.WORLD, Identifier.of(base.dimension));
        ServerWorld world = source.getServer().getWorld(key);
        if (world == null) {
            source.sendError(Text.literal("The world of base \"" + name + "\" is not loaded."));
            return 0;
        }

        player.teleport(world, base.x, base.y, base.z, Collections.emptySet(), base.yaw, base.pitch, true);
        source.sendFeedback(() -> Text.literal("Teleported to " + name), false);
        return 1;
    }

    private static int baseList(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        List<String> names = STORE.names(player.getUuid());
        if (names.isEmpty()) {
            source.sendFeedback(() -> Text.literal("You have no saved bases. Use /savebase <name>."), false);
        } else {
            source.sendFeedback(() -> Text.literal("Your bases (" + names.size() + "): " + String.join(", ", names)), false);
        }
        return names.size();
    }
}
