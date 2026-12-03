package moriz.orangesunshine.command;

import moriz.orangesunshine.platform.Services;

public interface PSCommands {
    static void bootstrap() {
        Services.events().onRegisterCommands(dispatcher -> {
            DrugCommand.register(dispatcher);
            HallucinateCommand.register(dispatcher);
            VomitCommand.register(dispatcher);
        });
    }
}
