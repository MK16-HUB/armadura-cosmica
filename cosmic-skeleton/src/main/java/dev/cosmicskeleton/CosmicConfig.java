package dev.cosmicskeleton;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CosmicConfig {
    public boolean enabled = true;
    public boolean skin = true;          // skin de esqueleto cósmico
    public boolean armor = true;         // armadura de netherita cósmica
    public boolean hood = true;          // capuz cósmico (camada externa da cabeça)
    public boolean robe = true;          // manto + ombreiras (camada externa do corpo)
    public boolean slim = false;         // modelo Alex (braços finos)
    public boolean everyone = false;     // aplica em todos os jogadores, não só em você
    public boolean rainbow = false;      // paleta arco-íris do Infinito
    public boolean cosmicSkull = false;  // crânio cósmico em vez de osso claro
    public float speed = 1.0f;           // velocidade da animação
    public int quality = 4;              // resolução da skin: 64 x quality (2 a 8)
    public boolean parallax = true;      // o fundo se desloca conforme você gira a câmera

    private static CosmicConfig instance = new CosmicConfig();

    public static CosmicConfig get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("cosmicskeleton.json");
    }

    public static void load() {
        try {
            Path p = path();
            if (Files.exists(p)) {
                try (Reader r = Files.newBufferedReader(p)) {
                    CosmicConfig c = new Gson().fromJson(r, CosmicConfig.class);
                    if (c != null) instance = c;
                }
            }
        } catch (Exception e) {
            CosmicSkeletonClient.LOGGER.warn("Não foi possível ler a config", e);
        }
    }

    public static void save() {
        try (Writer w = Files.newBufferedWriter(path())) {
            new GsonBuilder().setPrettyPrinting().create().toJson(instance, w);
        } catch (Exception e) {
            CosmicSkeletonClient.LOGGER.warn("Não foi possível salvar a config", e);
        }
    }
}
