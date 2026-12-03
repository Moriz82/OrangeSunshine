package moriz.orangesunshine.fabric;

import moriz.orangesunshine.OrangeSunshine;
import moriz.orangesunshine.PSGameplay;
import moriz.orangesunshine.command.PSCommands;
import moriz.orangesunshine.world.gen.PSWorldGen;
import net.fabricmc.api.ModInitializer;

public final class OrangeSunshineFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        OrangeSunshine.init();
        PSWorldGen.bootstrap();
        PSCommands.bootstrap();
        PSGameplay.bootstrap();
    }
}
