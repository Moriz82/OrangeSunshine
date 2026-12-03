package moriz.orangesunshine.config;

import java.io.IOException;
import java.nio.file.*;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.google.common.base.Suppliers;
import com.google.gson.*;
import com.mojang.logging.LogUtils;

import moriz.orangesunshine.platform.Services;

public interface JsonConfig {

    static <T> Supplier<JsonConfig.Loader<T>> create(String filename, Supplier<T> initializer) {
        return Suppliers.memoize(() -> new Loader<>(Services.platform().configDir().resolve(filename), initializer));
    }

    static final class Loader<T> {
        private static final Logger LOGGER = LogUtils.getLogger();
        private static final Gson GSON = new GsonBuilder()
                .setLenient()
                .setPrettyPrinting()
                .create();

        private final Path path;
        private final Supplier<T> initializer;
        @Nullable
        private T data;

        Loader(Path path, Supplier<T> initializer) {
            this.path = path;
            this.initializer = initializer;
        }

        public T getData() {
            if (data == null) {
                load();
            }
            return data;
        }

        /**
         * Reads the file. A file that cannot be read is copied to {@code <name>.bak} (or the first
         * free {@code <name>.bak.<n>}) before the defaults replace it. If the copy fails, the file
         * stays unchanged and the defaults apply only in memory.
         */
        @SuppressWarnings("unchecked")
        public void load() {
            T blank = initializer.get();
            data = null;
            boolean writeFile = true;
            if (Files.exists(path)) {
                try (var reader = Files.newBufferedReader(path)) {
                    data = (T) GSON.fromJson(reader, blank.getClass());
                } catch (IOException | JsonParseException e) {
                    writeFile = backUpInvalidFile(e);
                }
            }
            if (data == null) {
                data = blank;
            }
            if (writeFile) {
                save();
            }
        }

        private boolean backUpInvalidFile(Exception reason) {
            Path backup = path.resolveSibling(path.getFileName() + ".bak");
            for (int i = 1; Files.exists(backup); i++) {
                backup = path.resolveSibling(path.getFileName() + ".bak." + i);
            }
            try {
                Files.copy(path, backup);
            } catch (IOException e) {
                LOGGER.warn("Config file {} is invalid ({}). Using the defaults. Could not copy it to {} ({}), so the file stays unchanged.",
                        path, reason.getMessage(), backup, e.getMessage());
                return false;
            }
            LOGGER.warn("Config file {} is invalid ({}). Copied it to {} and wrote the defaults.", path, reason.getMessage(), backup);
            return true;
        }

        public void save() {
            try (var writer = Files.newBufferedWriter(path)) {
                GSON.toJson(getData(), writer);
            } catch (IOException e) {
                LOGGER.warn("Could not write config file {}: {}", path, e.getMessage());
            }
        }
    }
}
