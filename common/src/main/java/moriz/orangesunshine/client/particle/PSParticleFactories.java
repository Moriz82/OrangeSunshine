package moriz.orangesunshine.client.particle;

import java.util.List;
import java.util.function.Function;

import moriz.orangesunshine.particle.PSParticles;
import moriz.orangesunshine.platform.ClientHelper;
import moriz.orangesunshine.platform.Services;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.util.RandomSource;

/**
 * The particle provider registrations, as plain data. {@link #register()} hands them to the
 * loader through {@link Services#client()}.
 *
 * @author Sollace
 * @since 1 Jan 2023
 */
public interface PSParticleFactories {
    record Entry<T extends ParticleOptions>(ParticleType<T> type, Function<SpriteSet, ParticleProvider<T>> factory) {}

    static List<Entry<?>> entries() {
        return List.of(
                entry(PSParticles.EXHALED_SMOKE, ExhaledSmokeParticle::new),
                entry(PSParticles.BUBBLE, BubbleParticle::new)
        );
    }

    /** Registers every particle provider through {@link Services#client()}. */
    static void register() {
        ClientHelper client = Services.client();
        entries().forEach(entry -> register(client, entry));
    }

    private static <T extends ParticleOptions> void register(ClientHelper client, Entry<T> entry) {
        client.registerParticleProvider(entry.type(), entry.factory());
    }

    private static <T extends ParticleOptions> Entry<T> entry(ParticleType<T> type, ParticleSupplier<T> supplier) {
        return new Entry<>(type, sprites -> (effect, world, x, y, z, dx, dy, dz, random) ->
                supplier.get(effect, sprites, world, x, y, z, dx, dy, dz, random));
    }

    interface ParticleSupplier<T extends ParticleOptions> {
        Particle get(T effect, SpriteSet sprites, ClientLevel world, double x, double y, double z, double dx, double dy, double dz, RandomSource random);
    }
}
