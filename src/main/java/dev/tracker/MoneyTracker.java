package dev.tracker;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

import com.mojang.brigadier.arguments.StringArgumentType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class MoneyTracker implements ClientModInitializer {
    private static final Path SAVE = FabricLoader.getInstance().getConfigDir().resolve("donutmoneytracker.txt");
    private double spent, made;
    private boolean visible = true;

    @Override
    public void onInitializeClient() {
        load();

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay || !onDonut()) return;
            Parser.Result r = Parser.parse(message.getString());
            if (r == null) return;
            spent += r.spent();
            made += r.made();
            save();
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("donutmoneytracker", "hud"), (g, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!visible || mc.options.hideGui || !onDonut()) return;
            double net = made - spent;
            g.drawString(mc.font, "Spent: " + Parser.format(spent), 6, 6, 0xFFFF5555, true);
            g.drawString(mc.font, "Made: " + Parser.format(made), 6, 17, 0xFF55FF55, true);
            g.drawString(mc.font, "Net: " + Parser.format(net), 6, 28, net < 0 ? 0xFFFF5555 : 0xFF55FF55, true);
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            literal("tracker")
                .executes(c -> say(c.getSource(), "Spent " + Parser.format(spent) + ", made "
                        + Parser.format(made) + ", net " + Parser.format(made - spent)))
                .then(literal("spent").then(argument("amount", StringArgumentType.word())
                        .executes(c -> add(c.getSource(), StringArgumentType.getString(c, "amount"), true))))
                .then(literal("made").then(argument("amount", StringArgumentType.word())
                        .executes(c -> add(c.getSource(), StringArgumentType.getString(c, "amount"), false))))
                .then(literal("reset").executes(c -> {
                    spent = made = 0;
                    save();
                    return say(c.getSource(), "Tracker reset.");
                }))
                .then(literal("hud").executes(c -> {
                    visible = !visible;
                    return say(c.getSource(), visible ? "HUD on." : "HUD off.");
                }))));
    }

    /** Adds an amount typed by hand, such as 500k or 2.5m. */
    private int add(FabricClientCommandSource source, String typed, boolean isSpent) {
        if (!typed.matches("\\d+(\\.\\d+)?[kmbtKMBT]?")) {
            return say(source, "Type an amount like 500k or 2.5m.");
        }
        double value = Parser.amount(typed);
        if (isSpent) spent += value;
        else made += value;
        save();
        return say(source, "Added " + Parser.format(value) + (isSpent ? " to Spent." : " to Made."));
    }

    private static int say(FabricClientCommandSource source, String text) {
        source.sendFeedback(Component.literal(text));
        return 1;
    }

    private static boolean onDonut() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        return server != null && server.ip.toLowerCase().contains("donutsmp");
    }

    private void load() {
        try {
            String[] p = Files.readString(SAVE).trim().split(" ");
            spent = Double.parseDouble(p[0]);
            made = Double.parseDouble(p[1]);
        } catch (IOException | RuntimeException e) {
            // first run or unreadable file: start at zero
        }
    }

    private void save() {
        try {
            Files.writeString(SAVE, spent + " " + made);
        } catch (IOException e) {
            System.err.println("[MoneyTracker] could not save: " + e.getMessage());
        }
    }
}
