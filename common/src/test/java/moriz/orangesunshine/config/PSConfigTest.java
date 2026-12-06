package moriz.orangesunshine.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** FS 13: the config keys and defaults, and an old config file that still loads. */
class PSConfigTest {
    /**
     * A config written before Plan 3: it holds the removed keys {@code disableMolotovs} and
     * {@code ironDryingTableTickDuration}, an unknown key, and the seizure block at its Task 5
     * place under {@code substances}. It loads without a backup (it is not invalid), the keys
     * after the unknown ones still load, and every FS 13 key not in the file has its default.
     */
    @Test
    void oldConfigWithRemovedKeysLoads(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        Files.writeString(file, """
                {
                  "balancing": {
                    "disableMolotovs": true,
                    "ironDryingTableTickDuration": 4800,
                    "someFutureKey": { "nested": [1, 2, 3] },
                    "dryingTableTickDuration": 1234,
                    "substances": {
                      "seizure": { "chancePerSecond": 0.5 },
                      "removedSubstanceKey": "x",
                      "timeScale": 2.0
                    },
                    "worldGeneration": { "cannabis": { "enabled": false } }
                  }
                }
                """);

        PSConfig config = new JsonConfig.Loader<>(file, PSConfig::new).getData();
        PSConfig.Balancing balancing = config.balancing;

        assertEquals(1234, balancing.dryingTableTickDuration, "a key after the removed and unknown keys still loads");
        assertEquals(2.0f, balancing.substances.timeScale, "a key after an unknown key in a nested block still loads");
        assertFalse(balancing.worldGeneration.cannabis.enabled);
        assertFalse(Files.exists(dir.resolve("orangesunshine.json.bak")), "an old config is not treated as invalid");

        SubstanceConfig substances = balancing.substances;
        assertEquals(1200, substances.minActiveTicks);
        assertTrue(substances.interactionDamage);
        assertTrue(substances.lethalInteractions);
        assertTrue(substances.overdose);
        assertEquals(0.3f, substances.counterfeitLaceChance);
        assertEquals(0.05f, substances.ergotDropChance);
        assertEquals(0.25f, substances.riftSaltDropChance);
        assertTrue(substances.smokersCough);

        // FS 13 balancing.seizure: its own block, not under substances.
        assertEquals(0.04f, balancing.seizure.chancePerSecond);
        assertEquals(2400, balancing.seizure.cooldownTicks);
        assertEquals(100, balancing.seizure.collapseTicks);

        // FS 16.5 bong_water_uses keeps its camel-case key and its value.
        assertEquals(8, balancing.bongWaterUses);
        // FS 11 worldgen toggles not in the file.
        assertTrue(balancing.worldGeneration.psychOre.enabled);
        assertTrue(balancing.worldGeneration.ayahuasca.enabled);
        assertTrue(balancing.worldGeneration.shrooms.enabled);
        assertTrue(balancing.worldGeneration.sanPedro.enabled);
        assertTrue(balancing.worldGeneration.mushroomCubensis.enabled);
        assertTrue(balancing.worldGeneration.kava.enabled);

        // The rewritten file drops the removed keys and has the FS 13 keys.
        JsonObject saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("balancing");
        assertFalse(saved.has("disableMolotovs"));
        assertFalse(saved.has("ironDryingTableTickDuration"));
        assertFalse(saved.has("someFutureKey"));
        assertFalse(saved.getAsJsonObject("substances").has("seizure"));
        assertTrue(saved.has("seizure"));
        assertTrue(saved.has("bongWaterUses"));
        assertEquals(1234, saved.get("dryingTableTickDuration").getAsInt());
    }

    /** FS 13 defaults of a new config. */
    @Test
    void defaultsMatchFeatureSpec() {
        PSConfig.Balancing balancing = new PSConfig().balancing;
        SubstanceConfig substances = balancing.substances;
        assertEquals(1.0f, substances.timeScale);
        assertEquals(1200, substances.minActiveTicks);
        assertEquals(0.04f, balancing.seizure.chancePerSecond);
        assertEquals(2400, balancing.seizure.cooldownTicks);
        assertEquals(100, balancing.seizure.collapseTicks);
        assertEquals(8, balancing.bongWaterUses);
    }

    /** FS 13, owner decision P4-R6: the designed breakthrough is on by default. */
    @Test
    void breakthroughsDefaultTrue() {
        assertTrue(new PSConfig().balancing.substances.breakthroughs);
    }

    /** A config written before the switch existed loads with the switch on and without a backup. */
    @Test
    void configWithoutBreakthroughsKeyLoads(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("orangesunshine.json");
        Files.writeString(file, "{ \"balancing\": { \"substances\": { \"timeScale\": 2.0 } } }");
        PSConfig config = new JsonConfig.Loader<>(file, PSConfig::new).getData();
        assertEquals(2.0f, config.balancing.substances.timeScale);
        assertTrue(config.balancing.substances.breakthroughs);
        assertFalse(Files.exists(dir.resolve("orangesunshine.json.bak")));
    }
}
