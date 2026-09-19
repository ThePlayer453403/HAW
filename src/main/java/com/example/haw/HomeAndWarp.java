package com.example.haw;

import com.example.haw.client.DataRequestC2SPayload;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.Commands.CommandSelection;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.Relative;

import java.util.Collections;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class HomeAndWarp implements ModInitializer {
    private static final int PAGE_SIZE = 8;
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT);

    @Override
    public void onInitialize() {
        HawDataManager.init();
        CommandRegistrationCallback.EVENT.register(new CommandRegistrationCallback() {
            @Override
            public void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registryAccess, CommandSelection environment) {
                registerCommands(dispatcher);
            }
        });

        PayloadTypeRegistry.serverboundPlay().register(DataRequestC2SPayload.ID, DataRequestC2SPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(DataSendS2CPayload.ID, DataSendS2CPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DataRequestC2SPayload.ID, (payload, context) -> {
            DataSendS2CPayload response;
            if (payload.pointType().contains("warp")) {
                response = new DataSendS2CPayload(payload.pointType(), HawDataManager.warps());
            } else if (payload.pointType().contains("home")) {
                response = new DataSendS2CPayload(payload.pointType(), HawDataManager.homes(context.player().getUUID().toString()));
            } else {
                return;
            }
            ServerPlayNetworking.send(context.player(), response);
        });
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("home")
                .then(literal("create").then(argument("name", StringArgumentType.word())
                        .executes(ctx -> createHome(ctx, ""))
                        .then(argument("note", StringArgumentType.greedyString()).executes(ctx -> createHome(ctx, StringArgumentType.getString(ctx, "note"))))))
                .then(literal("tp").then(argument("name", StringArgumentType.word()).suggests(HomeAndWarp::suggestHomeNames).executes(ctx -> tpHome(ctx))))
                .then(literal("delete").then(argument("name", StringArgumentType.word()).suggests(HomeAndWarp::suggestHomeNames).executes(ctx -> deleteHome(ctx))))
                .then(literal("confirm").executes(ctx -> confirmHome(ctx)))
                .then(literal("list").executes(ctx -> listHome(ctx, 1)).then(argument("page", IntegerArgumentType.integer(1)).executes(ctx -> listHome(ctx, IntegerArgumentType.getInteger(ctx, "page")))))
                .then(literal("rename").then(argument("old", StringArgumentType.word()).suggests(HomeAndWarp::suggestHomeNames).then(argument("name", StringArgumentType.word()).executes(ctx -> renameHome(ctx)))))
                .then(literal("renote").then(argument("name", StringArgumentType.word()).suggests(HomeAndWarp::suggestHomeNames).then(argument("note", StringArgumentType.greedyString()).executes(ctx -> renoteHome(ctx)))))
                .then(literal("look").then(argument("name", StringArgumentType.word()).suggests(HomeAndWarp::suggestHomeNames).executes(ctx -> lookHome(ctx))))
                .then(literal("found").then(argument("text", StringArgumentType.greedyString()).executes(ctx -> foundHome(ctx)))));

        dispatcher.register(literal("warp")
                .then(literal("create").then(argument("name", StringArgumentType.word())
                        .executes(ctx -> createWarp(ctx, ""))
                        .then(argument("note", StringArgumentType.greedyString()).executes(ctx -> createWarp(ctx, StringArgumentType.getString(ctx, "note"))))))
                .then(literal("tp").then(argument("name", StringArgumentType.word()).suggests(HomeAndWarp::suggestWarpNames).executes(ctx -> tpWarp(ctx))))
                .then(literal("delete").then(argument("name", StringArgumentType.word()).suggests(HomeAndWarp::suggestWarpNames).executes(ctx -> deleteWarp(ctx))))
                .then(literal("confirm").executes(ctx -> confirmWarp(ctx)))
                .then(literal("list").executes(ctx -> listWarp(ctx, 1)).then(argument("page", IntegerArgumentType.integer(1)).executes(ctx -> listWarp(ctx, IntegerArgumentType.getInteger(ctx, "page")))))
                .then(literal("rename").then(argument("old", StringArgumentType.word()).suggests(HomeAndWarp::suggestWarpNames).then(argument("name", StringArgumentType.word()).executes(ctx -> renameWarp(ctx)))))
                .then(literal("renote").then(argument("name", StringArgumentType.word()).suggests(HomeAndWarp::suggestWarpNames).then(argument("note", StringArgumentType.greedyString()).executes(ctx -> renoteWarp(ctx)))))
                .then(literal("look").then(argument("name", StringArgumentType.word()).suggests(HomeAndWarp::suggestWarpNames).executes(ctx -> lookWarp(ctx))))
                .then(literal("found").then(argument("text", StringArgumentType.greedyString()).executes(ctx -> foundWarp(ctx)))));

        dispatcher.register(literal("haw")
                .then(literal("op")
                        .then(literal("add").then(argument("player", StringArgumentType.word()).executes(ctx -> addManager(ctx))))
                        .then(literal("delete").then(argument("player", StringArgumentType.word()).executes(ctx -> removeManager(ctx))))
                        .then(literal("list").executes(ctx -> listManagers(ctx))))
                .then(literal("set")
                        .then(literal("homenum").then(argument("value", IntegerArgumentType.integer(-1)).executes(ctx -> setHomeNum(ctx))))
                        .then(literal("warpnum").then(argument("value", IntegerArgumentType.integer(-1)).executes(ctx -> setWarpNum(ctx))))));
    }

    private static int createHome(CommandContext<CommandSourceStack> ctx, String note) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String playerId = player.getUUID().toString();
        String name = StringArgumentType.getString(ctx, "name");
        Map<String, TeleportPoint> homes = HawDataManager.homes(playerId);
        int limit = HawDataManager.maxHomes();
        if (!homes.containsKey(name) && limit >= 0 && homes.size() >= limit) {
            send(player, tr("haw.home.limit", limit));
            return 0;
        }
        homes.put(name, new TeleportPoint(name, note, player, playerId, ctx.getSource().getLevel()));
        updateHome(player);
        HawDataManager.saveHomes();
        send(player, tr("haw.home.created", name));
        return 1;
    }

    private static int tpHome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        TeleportPoint point = HawDataManager.homes(player.getUUID().toString()).get(StringArgumentType.getString(ctx, "name"));
        if (point == null) {
            send(player, tr("haw.home.missing"));
            return 0;
        }
        return teleport(ctx, player, point, "haw.home.teleported");
    }

    private static int deleteHome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String name = StringArgumentType.getString(ctx, "name");
        Map<String, TeleportPoint> homes = HawDataManager.homes(player.getUUID().toString());
        if (!homes.containsKey(name)) {
            send(player, tr("haw.home.missing"));
            return 0;
        }
        pendingHomeDelete = name;
        send(player, tr("haw.confirm", name));
        return 1;
    }

    private static int confirmHome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (pendingHomeDelete == null) {
            send(player, tr("haw.nothing_confirm"));
            return 0;
        }
        HawDataManager.homes(player.getUUID().toString()).remove(pendingHomeDelete);
        updateHome(player);
        HawDataManager.saveHomes();
        send(player, tr("haw.home.deleted", pendingHomeDelete));
        pendingHomeDelete = null;
        return 1;
    }

    private static String pendingHomeDelete;
    private static String pendingWarpDelete;

    private static int listHome(CommandContext<CommandSourceStack> ctx, int page) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return list(player, HawDataManager.homes(player.getUUID().toString()), page, "/home", "haw.home.list", "haw.home.empty");
    }

    private static int renameHome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Map<String, TeleportPoint> homes = HawDataManager.homes(player.getUUID().toString());
        String old = StringArgumentType.getString(ctx, "old");
        String name = StringArgumentType.getString(ctx, "name");
        TeleportPoint point = homes.remove(old);
        if (point == null) {
            send(player, tr("haw.home.missing"));
            return 0;
        }
        point.name = name;
        homes.put(name, point);
        updateHome(player);
        HawDataManager.saveHomes();
        send(player, tr("haw.renamed", old, name));
        return 1;
    }

    private static int renoteHome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        TeleportPoint point = HawDataManager.homes(player.getUUID().toString()).get(StringArgumentType.getString(ctx, "name"));
        if (point == null) {
            send(player, tr("haw.home.missing"));
            return 0;
        }
        point.note = StringArgumentType.getString(ctx, "note");
        updateHome(player);
        HawDataManager.saveHomes();
        send(player, tr("haw.renoted", point.name));
        return 1;
    }

    private static int lookHome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        TeleportPoint point = HawDataManager.homes(player.getUUID().toString()).get(StringArgumentType.getString(ctx, "name"));
        if (point == null) {
            send(player, tr("haw.home.missing"));
            return 0;
        }
        send(player, detail(point));
        return 1;
    }

    private static int foundHome(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        return found(player, HawDataManager.homes(player.getUUID().toString()), StringArgumentType.getString(ctx, "text"), "/home");
    }

    private static int createWarp(CommandContext<CommandSourceStack> ctx, String note) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!canManageWarp(ctx.getSource(), player)) {
            send(player, tr("haw.no_permission"));
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name");
        Map<String, TeleportPoint> warps = HawDataManager.warps();
        int limit = HawDataManager.maxWarps();
        if (!warps.containsKey(name) && limit >= 0 && warps.size() >= limit) {
            send(player, tr("haw.warp.limit", limit));
            return 0;
        }
        warps.put(name, new TeleportPoint(name, note, player, player.getUUID().toString(), ctx.getSource().getLevel()));
        updateWarp(ctx.getSource().getServer());
        HawDataManager.saveWarps();
        send(player, tr("haw.warp.created", name));
        return 1;
    }

    private static int tpWarp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        TeleportPoint point = HawDataManager.warps().get(StringArgumentType.getString(ctx, "name"));
        if (point == null) {
            send(player, tr("haw.warp.missing"));
            return 0;
        }
        return teleport(ctx, player, point, "haw.warp.teleported");
    }

    private static int deleteWarp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!canManageWarp(ctx.getSource(), player)) {
            send(player, tr("haw.no_permission"));
            return 0;
        }
        String name = StringArgumentType.getString(ctx, "name");
        if (!HawDataManager.warps().containsKey(name)) {
            send(player, tr("haw.warp.missing"));
            return 0;
        }
        pendingWarpDelete = name;
        send(player, tr("haw.confirm", name));
        return 1;
    }

    private static int confirmWarp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!canManageWarp(ctx.getSource(), player)) {
            send(player, tr("haw.no_permission"));
            return 0;
        }
        if (pendingWarpDelete == null) {
            send(player, tr("haw.nothing_confirm"));
            return 0;
        }
        HawDataManager.warps().remove(pendingWarpDelete);
        updateWarp(ctx.getSource().getServer());
        HawDataManager.saveWarps();
        send(player, tr("haw.warp.deleted", pendingWarpDelete));
        pendingWarpDelete = null;
        return 1;
    }

    private static int listWarp(CommandContext<CommandSourceStack> ctx, int page) throws CommandSyntaxException {
        return list(ctx.getSource().getPlayerOrException(), HawDataManager.warps(), page, "/warp", "haw.warp.list", "haw.warp.empty");
    }

    private static int renameWarp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!canManageWarp(ctx.getSource(), player)) {
            send(player, tr("haw.no_permission"));
            return 0;
        }
        String old = StringArgumentType.getString(ctx, "old");
        String name = StringArgumentType.getString(ctx, "name");
        TeleportPoint point = HawDataManager.warps().remove(old);
        if (point == null) {
            send(player, tr("haw.warp.missing"));
            return 0;
        }
        point.name = name;
        HawDataManager.warps().put(name, point);
        updateWarp(ctx.getSource().getServer());
        HawDataManager.saveWarps();
        send(player, tr("haw.renamed", old, name));
        return 1;
    }

    private static int renoteWarp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!canManageWarp(ctx.getSource(), player)) {
            send(player, tr("haw.no_permission"));
            return 0;
        }
        TeleportPoint point = HawDataManager.warps().get(StringArgumentType.getString(ctx, "name"));
        if (point == null) {
            send(player, tr("haw.warp.missing"));
            return 0;
        }
        point.note = StringArgumentType.getString(ctx, "note");
        updateWarp(ctx.getSource().getServer());
        HawDataManager.saveWarps();
        send(player, tr("haw.renoted", point.name));
        return 1;
    }

    private static int lookWarp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        TeleportPoint point = HawDataManager.warps().get(StringArgumentType.getString(ctx, "name"));
        if (point == null) {
            send(player, tr("haw.warp.missing"));
            return 0;
        }
        send(player, detail(point));
        return 1;
    }

    private static int foundWarp(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        return found(ctx.getSource().getPlayerOrException(), HawDataManager.warps(), StringArgumentType.getString(ctx, "text"), "/warp");
    }

    private static int addManager(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer executor = ctx.getSource().getPlayerOrException();
        if (!isOperator(ctx.getSource(), executor)) {
            send(executor, tr("haw.no_permission"));
            return 0;
        }
        String player = StringArgumentType.getString(ctx, "player");
        HawDataManager.addWarpManager(player);
        send(executor, tr("haw.op.added", player));
        return 1;
    }

    private static int removeManager(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer executor = ctx.getSource().getPlayerOrException();
        if (!isOperator(ctx.getSource(), executor)) {
            send(executor, tr("haw.no_permission"));
            return 0;
        }
        String player = StringArgumentType.getString(ctx, "player");
        HawDataManager.removeWarpManager(player);
        send(executor, tr("haw.op.removed", player));
        return 1;
    }

    private static int listManagers(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer executor = ctx.getSource().getPlayerOrException();
        if (!isOperator(ctx.getSource(), executor)) {
            send(executor, tr("haw.no_permission"));
            return 0;
        }
        send(executor, lit(HawDataManager.warpManagers().toString()));
        return 1;
    }

    private static int setHomeNum(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer executor = ctx.getSource().getPlayerOrException();
        if (!isOperator(ctx.getSource(), executor)) {
            send(executor, tr("haw.no_permission"));
            return 0;
        }
        int value = IntegerArgumentType.getInteger(ctx, "value");
        HawDataManager.setMaxHomes(value);
        send(executor, tr("haw.config.homenum", value));
        return 1;
    }

    private static int setWarpNum(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer executor = ctx.getSource().getPlayerOrException();
        if (!isOperator(ctx.getSource(), executor)) {
            send(executor, tr("haw.no_permission"));
            return 0;
        }
        int value = IntegerArgumentType.getInteger(ctx, "value");
        HawDataManager.setMaxWarps(value);
        send(executor, tr("haw.config.warpnum", value));
        return 1;
    }

    private static boolean canManageWarp(CommandSourceStack source, ServerPlayer player) {
        return isOperator(source, player) || HawDataManager.isWarpManager(player.getUUID().toString()) || HawDataManager.isWarpManager(playerName(player));
    }

    private static boolean isOperator(CommandSourceStack source, ServerPlayer player) {
        return source.permissions().hasPermission(Permissions.COMMANDS_ADMIN) || player.permissions().hasPermission(Permissions.COMMANDS_ADMIN);
    }

//    private static boolean hasPermission(Object target, int level) {
//        for (java.lang.reflect.Method method : target.getClass().getMethods()) {
//            if (method.getParameterTypes().length == 1
//                    && method.getParameterTypes()[0] == int.class
//                    && (method.getReturnType() == boolean.class || method.getReturnType() == Boolean.class)) {
//                try {
//                    Object result = method.invoke(target, Integer.valueOf(level));
//                    if (Boolean.TRUE.equals(result)) {
//                        return true;
//                    }
//                } catch (Exception ignored) {
//                }
//            }
//        }
//        return false;
//    }

    private static CompletableFuture<Suggestions> suggestHomeNames(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) throws CommandSyntaxException {
        return suggestNames(HawDataManager.homes(ctx.getSource().getPlayerOrException().getUUID().toString()), builder);
    }

    private static CompletableFuture<Suggestions> suggestWarpNames(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return suggestNames(HawDataManager.warps(), builder);
    }

    private static CompletableFuture<Suggestions> suggestNames(Map<String, TeleportPoint> points, SuggestionsBuilder builder) {
        String remaining = builder.getRemainingLowerCase();
        for (String name : points.keySet()) {
            if (name != null && name.toLowerCase(Locale.ROOT).startsWith(remaining)) {
                builder.suggest(name);
            }
        }
        return builder.buildFuture();
    }

    private static String playerName(ServerPlayer player) {
        try {
            Object profile = player.getGameProfile();
            try {
                Object value = profile.getClass().getMethod("getName").invoke(profile);
                return String.valueOf(value);
            } catch (Exception ignored) {
                Object value = profile.getClass().getMethod("name").invoke(profile);
                return String.valueOf(value);
            }
        } catch (Exception ignored) {
            return "";
        }
    }

    private static int teleport(CommandContext<CommandSourceStack> ctx, ServerPlayer player, TeleportPoint point, String messageKey) {
        String worldId = point.world == null || point.world.isEmpty() ? "minecraft:overworld" : point.world;
        ServerLevel world = HawDataManager.findWorld(ctx.getSource().getLevel().getServer(), worldId);
        if (world == null) {
            send(player, tr("haw.world.missing", worldId));
            return 0;
        }
        player.teleportTo(world, point.x, point.y, point.z, Collections.<Relative>emptySet(), point.yaw, point.pitch, true);
        send(player, tr(messageKey, point.name));
        return 1;
    }

    private static int list(ServerPlayer player, Map<String, TeleportPoint> points, int page, String cmdBase, String titleKey, String emptyKey) {
        if (points.isEmpty()) {
            send(player, tr(emptyKey));
            return 0;
        }
        List<TeleportPoint> sorted = sorted(points);
        int maxPage = Math.max(1, (sorted.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int current = Math.min(page, maxPage);
        send(player, tr(titleKey, current, maxPage));
        int start = (current - 1) * PAGE_SIZE;
        int end = Math.min(sorted.size(), start + PAGE_SIZE);
        for (int i = start; i < end; i++) {
            TeleportPoint point = sorted.get(i);
            MutableComponent line = lit("#" + (i + 1) + " ").withStyle(ChatFormatting.YELLOW);
            line.append(clickable(cmdBase, point.name));
            if (point.note != null && point.note.length() > 0) {
                line.append(lit("  " + point.note).withStyle(ChatFormatting.WHITE));
            }
            line.append(lit("  " + DATE_FORMAT.format(new Date(point.createdAt))).withStyle(ChatFormatting.GRAY));
            send(player, line);
        }
        return 1;
    }

    private static int found(ServerPlayer player, Map<String, TeleportPoint> points, String text, String cmdBase) {
        int count = 0;
        String needle = text.toLowerCase(Locale.ROOT);
        for (TeleportPoint point : sorted(points)) {
            String haystack = ((point.name == null ? "" : point.name) + " " + (point.note == null ? "" : point.note)).toLowerCase(Locale.ROOT);
            if (haystack.contains(needle)) {
                MutableComponent line = lit("#" + (++count) + " ").withStyle(ChatFormatting.YELLOW);
                line.append(clickable(cmdBase, point.name));
                if (point.note != null && point.note.length() > 0) {
                    line.append(lit("  " + point.note).withStyle(ChatFormatting.WHITE));
                }
                send(player, line);
            }
        }
        if (count == 0) {
            send(player, tr("haw.no_match"));
        }
        return count;
    }

    private static List<TeleportPoint> sorted(Map<String, TeleportPoint> points) {
        List<TeleportPoint> sorted = new ArrayList<TeleportPoint>(points.values());
        sorted.sort(new Comparator<TeleportPoint>() {
            @Override
            public int compare(TeleportPoint left, TeleportPoint right) {
                return Long.compare(left.createdAt, right.createdAt);
            }
        });
        return sorted;
    }

    private static MutableComponent detail(TeleportPoint point) {
        return lit(point.name + " @ " + point.world + " " + format(point.x) + ", " + format(point.y) + ", " + format(point.z) + " " + DATE_FORMAT.format(new Date(point.createdAt)) + (point.note == null || point.note.length() == 0 ? "" : " - " + point.note));
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static MutableComponent clickable(String cmdBase, String name) {
        String command = cmdBase + " tp " + name;
        return lit(name).withStyle(ChatFormatting.GREEN).withStyle(style -> style
                .withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(tr("haw.point.hover", name))));
    }

    private static void send(ServerPlayer player, Component text) {
        player.sendSystemMessage(text);
    }

    private static MutableComponent lit(String value) {
        return Component.literal(value);
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    private static void updateHome(ServerPlayer player) {
        DataSendS2CPayload payload = new DataSendS2CPayload("home", HawDataManager.homes(player.getUUID().toString()));
        ServerPlayNetworking.send(player, payload);
    }

    private static void updateWarp(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(player -> {
            DataSendS2CPayload payload = new DataSendS2CPayload("warp", HawDataManager.warps());
            ServerPlayNetworking.send(player, payload);
        });
    }
}