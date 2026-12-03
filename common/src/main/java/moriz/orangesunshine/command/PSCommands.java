package moriz.orangesunshine.command;

import moriz.orangesunshine.platform.Services;

/**
 * @author Sollace
 * @since 1 Jan 2023
 */
public interface PSCommands {
    static void bootstrap() {
        Services.events().onRegisterCommands(dispatcher -> {
            DrugCommand.register(dispatcher);
            HallucinateCommand.register(dispatcher);
            VomitCommand.register(dispatcher);
        });
    }
}
