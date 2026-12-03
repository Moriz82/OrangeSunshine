package moriz.orangesunshine.config;

import java.io.IOException;
import java.nio.file.*;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;

import com.google.common.base.Suppliers;
import com.google.gson.*;

import moriz.orangesunshine.platform.Services;

public interface JsonConfig {

    static <T> Supplier<JsonConfig.Loader<T>> create(String filename, Supplier<T> initializer) {
        return Suppliers.memoize(() -> new Loader<>(Services.platform().configDir().resolve(filename), initializer));
    }

    static final class Loader<T> {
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

        @SuppressWarnings("unchecked")
        public void load() {
            T blank = initializer.get();
            data = null;
            if (Files.exists(path)) {
                try (var reader = Files.newBufferedReader(path)) {
                    data = (T) GSON.fromJson(reader, blank.getClass());
                } catch (IOException | JsonParseException e) {}
            }
            if (data == null) {
                data = blank;
            }
            save();
        }

        public void save() {
            try (var writer = Files.newBufferedWriter(path)) {
                GSON.toJson(getData(), writer);
            } catch (IOException e) {}
        }
    }
}
