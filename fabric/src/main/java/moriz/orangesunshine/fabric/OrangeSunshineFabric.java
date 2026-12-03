package moriz.orangesunshine.fabric;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSGameplay;
import moriz.orangesunshine.command.PSCommands;
import moriz.orangesunshine.entity.drug.DrugProperties;
import moriz.orangesunshine.world.gen.PSWorldGen;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;

public final class OrangeSunshineFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) ->
                DrugProperties.of(newPlayer).copyFrom(DrugProperties.of(oldPlayer), alive));

        OrangeSunshine.init();
        PSWorldGen.bootstrap();
        PSCommands.bootstrap();
        PSGameplay.bootstrap();
    }
}
