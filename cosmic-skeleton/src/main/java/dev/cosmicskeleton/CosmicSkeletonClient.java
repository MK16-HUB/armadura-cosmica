package dev.cosmicskeleton;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public class CosmicSkeletonClient implements ClientModInitializer {
    public static final String MOD_ID = "cosmicskeleton";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Identifier TEXTURE_ID = Identifier.fromNamespaceAndPath(MOD_ID, "skin");
    // Texturas originais da armadura de netherita: registramos as nossas por cima, com o mesmo id.
    private static final Identifier ARMOR1_ID = Identifier.fromNamespaceAndPath("minecraft",
            "textures/entity/equipment/humanoid/netherite.png");
    private static final Identifier ARMOR2_ID = Identifier.fromNamespaceAndPath("minecraft",
            "textures/entity/equipment/humanoid_leggings/netherite.png");

    private static final ClientAsset.Texture BODY = new ClientAsset.ResourceTexture(TEXTURE_ID, TEXTURE_ID);

    private record Frame(int[] data, int w, int h) {}

    /** Uma textura dinâmica que substitui (ou cria) a textura de um id. */
    private static final class Slot {
        final Identifier id;
        final AtomicReference<Frame> latest = new AtomicReference<>();
        DynamicTexture tex;
        int w, h, checkCounter;

        Slot(Identifier id) {
            this.id = id;
        }

        void tick(Minecraft mc, boolean want) {
            if (!want) {
                if (tex != null) {
                    mc.getTextureManager().release(id); // devolve a textura original
                    tex = null;
                    w = 0;
                    h = 0;
                }
                latest.set(null);
                return;
            }
            Frame f = latest.getAndSet(null);
            if (f == null) {
                // se um recarregamento de recursos derrubou a nossa textura, registra de novo
                if (tex != null && ++checkCounter % 40 == 0 && mc.getTextureManager().getTexture(id) != tex) {
                    mc.getTextureManager().register(id, tex);
                }
                return;
            }
            if (tex == null || w != f.w() || h != f.h()) {
                NativeImage image = new NativeImage(NativeImage.Format.RGBA, f.w(), f.h(), true);
                tex = new DynamicTexture(() -> "cosmicskeleton " + id, image);
                mc.getTextureManager().register(id, tex);
                w = f.w();
                h = f.h();
            }
            NativeImage img = tex.getPixels();
            if (img == null) return;
            int[] d = f.data();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    img.setPixelABGR(x, y, d[y * w + x]);
                }
            }
            tex.upload();
        }
    }

    private static final Slot SKIN = new Slot(TEXTURE_ID);
    private static final Slot ARMOR1 = new Slot(ARMOR1_ID);
    private static final Slot ARMOR2 = new Slot(ARMOR2_ID);

    private static volatile boolean activeSkin;
    private static volatile boolean activeArmor;
    private static volatile float camYaw;
    private static volatile float camPitch;
    private static volatile ArmorMask[] pendingMasks;

    @Override
    public void onInitializeClient() {
        CosmicConfig.load();
        ClientTickEvents.END_CLIENT_TICK.register(CosmicSkeletonClient::tick);
        registerCommands();

        Thread worker = new Thread(CosmicSkeletonClient::workerLoop, "cosmicskeleton-painter");
        worker.setDaemon(true);
        worker.start();
        LOGGER.info("Cosmic Skeleton carregado. Use /cosmicskeleton para configurar.");
    }

    public static ClientAsset.Texture body() {
        return BODY;
    }

    public static boolean shouldApply(Entity entity) {
        CosmicConfig cfg = CosmicConfig.get();
        if (!cfg.enabled || !cfg.skin || SKIN.tex == null) return false;
        return cfg.everyone || entity == Minecraft.getInstance().player;
    }

    // ---------------------------------------------------------- thread de pintura

    private static void workerLoop() {
        SkinPainter skin = new SkinPainter();
        ArmorPainter armor = new ArmorPainter();
        ArmorMask[] appliedMasks = null;
        long start = System.nanoTime();

        while (true) {
            long frameStart = System.nanoTime();
            try {
                CosmicConfig c = CosmicConfig.get();
                int s = Math.max(2, Math.min(8, c.quality));
                float t = (frameStart - start) / 1.0e9f * c.speed;

                if (activeSkin) {
                    if (skin.needsRebuild(s, c.slim, c.hood, c.robe)) skin.rebuild(s, c.slim, c.hood, c.robe);
                    int size = 64 * s;
                    int[] buf = new int[size * size];
                    skin.paint(buf, t, c, camYaw, camPitch);
                    SKIN.latest.set(new Frame(buf, size, size));
                }

                ArmorMask[] pm = pendingMasks;
                if (activeArmor && pm != null) {
                    if (pm != appliedMasks) {
                        armor.setMasks(pm[0], pm[1]);
                        appliedMasks = pm;
                    }
                    if (armor.needsRebuild(s)) armor.rebuild(s);
                    int aw = armor.width(), ah = armor.height();
                    int[] a = new int[aw * ah];
                    int[] b = new int[aw * ah];
                    armor.paint(a, b, t, c, camYaw, camPitch);
                    ARMOR1.latest.set(new Frame(a, aw, ah));
                    ARMOR2.latest.set(new Frame(b, aw, ah));
                }

                long sleepMs = 50L - (System.nanoTime() - frameStart) / 1_000_000L;
                Thread.sleep(Math.max(5L, sleepMs));
            } catch (InterruptedException e) {
                return;
            } catch (Throwable e) {
                LOGGER.error("Erro ao pintar as texturas", e);
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException ie) {
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------ thread do jogo

    private static ArmorMask loadMask(Minecraft mc, Identifier id) {
        try {
            var res = mc.getResourceManager().getResource(id);
            if (res.isPresent()) {
                try (InputStream in = res.get().open()) {
                    return ArmorMask.fromStream(in);
                }
            }
        } catch (Throwable e) {
            LOGGER.warn("Não consegui ler a textura original {}: {}", id, e.toString());
        }
        return ArmorMask.solid();
    }

    private static void tick(Minecraft mc) {
        CosmicConfig cfg = CosmicConfig.get();
        boolean on = cfg.enabled && mc.player != null;
        activeSkin = on && cfg.skin;
        activeArmor = on && cfg.armor;

        if (on) {
            camYaw = mc.player.getYRot();
            camPitch = mc.player.getXRot();
        }
        if (activeArmor && pendingMasks == null) {
            pendingMasks = new ArmorMask[]{loadMask(mc, ARMOR1_ID), loadMask(mc, ARMOR2_ID)};
        }

        SKIN.tick(mc, activeSkin);
        ARMOR1.tick(mc, activeArmor);
        ARMOR2.tick(mc, activeArmor);
    }

    // ---------------------------------------------------------------- comandos

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) -> {
            LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal("cosmicskeleton");

            root.then(toggle("enabled", v -> CosmicConfig.get().enabled = v));
            root.then(toggle("skin", v -> CosmicConfig.get().skin = v));
            root.then(toggle("armor", v -> CosmicConfig.get().armor = v));
            root.then(toggle("hood", v -> CosmicConfig.get().hood = v));
            root.then(toggle("robe", v -> CosmicConfig.get().robe = v));
            root.then(toggle("slim", v -> CosmicConfig.get().slim = v));
            root.then(toggle("everyone", v -> CosmicConfig.get().everyone = v));
            root.then(toggle("parallax", v -> CosmicConfig.get().parallax = v));

            root.then(ClientCommands.literal("palette")
                    .then(choice("cosmic", "Paleta: cósmica", () -> CosmicConfig.get().rainbow = false))
                    .then(choice("rainbow", "Paleta: arco-íris", () -> CosmicConfig.get().rainbow = true)));

            root.then(ClientCommands.literal("skull")
                    .then(choice("bone", "Crânio: osso claro", () -> CosmicConfig.get().cosmicSkull = false))
                    .then(choice("cosmic", "Crânio: cósmico", () -> CosmicConfig.get().cosmicSkull = true)));

            root.then(ClientCommands.literal("speed")
                    .then(ClientCommands.argument("value", FloatArgumentType.floatArg(0.1f, 5f))
                            .executes(ctx -> {
                                float v = FloatArgumentType.getFloat(ctx, "value");
                                return apply(ctx, "Velocidade: " + v, () -> CosmicConfig.get().speed = v);
                            })));

            root.then(ClientCommands.literal("quality")
                    .then(ClientCommands.argument("value", IntegerArgumentType.integer(2, 8))
                            .executes(ctx -> {
                                int v = IntegerArgumentType.getInteger(ctx, "value");
                                return apply(ctx, "Qualidade: " + v + " (" + (64 * v) + " px de largura)",
                                        () -> CosmicConfig.get().quality = v);
                            })));

            dispatcher.register(root);
        });
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> toggle(String name, Consumer<Boolean> setter) {
        return ClientCommands.literal(name)
                .then(ClientCommands.literal("on")
                        .executes(ctx -> apply(ctx, name + ": ligado", () -> setter.accept(true))))
                .then(ClientCommands.literal("off")
                        .executes(ctx -> apply(ctx, name + ": desligado", () -> setter.accept(false))));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> choice(String name, String msg, Runnable action) {
        return ClientCommands.literal(name).executes(ctx -> apply(ctx, msg, action));
    }

    private static int apply(CommandContext<FabricClientCommandSource> ctx, String msg, Runnable action) {
        action.run();
        CosmicConfig.save();
        ctx.getSource().sendFeedback(Component.literal("[Cosmic Skeleton] " + msg));
        return 1;
    }
}
