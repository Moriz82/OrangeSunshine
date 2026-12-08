package moriz.orangesunshine.neoforge.clienttest;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;

import moriz.orangesunshine.client.clienttest.Image;
import moriz.orangesunshine.client.clienttest.ScenarioCommands;
import moriz.orangesunshine.client.clienttest.ScenarioHost;
import moriz.orangesunshine.test.PlaytestResults;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@link ScenarioHost} for the NeoForge client playtest driver (Plan 4 Task 6). The scenario runs on the driver's own
 * thread. {@link #waitTicks} blocks on the client tick counter that {@link #onClientTick} advances, and
 * {@link #onClient} runs a step through {@link Minecraft#submit} and waits for it with a stall limit. A screenshot
 * renders one frame at 854 x 480 with partial tick 0.5, like Fabric's {@code takeScreenshot}, and reads it with
 * {@link Screenshot#takeScreenshot(RenderTarget, java.util.function.Consumer)}. That copy finishes on a later
 * frame, so the host ticks until it is done ({@link #waitUntil}) instead of joining it.
 */
final class ThreadedScenarioHost implements ScenarioHost {
    static final int SHOT_WIDTH = 854;
    static final int SHOT_HEIGHT = 480;
    private static final int SHOT_TICKS = 200;
    /** The client must tick, and a client or server step must finish, within this. */
    static final long STALL_SECONDS = 120;

    /** Partial tick 0.5 for game time and real time (Fabric's {@code withTickDelta(0.5f)}). */
    private static final DeltaTracker SHOT_DELTA = new DeltaTracker() {
        @Override
        public float getGameTimeDeltaTicks() {
            return 0.5f;
        }

        @Override
        public float getGameTimeDeltaPartialTick(boolean runsNormally) {
            return 0.5f;
        }

        @Override
        public float getRealtimeDeltaTicks() {
            return 0.5f;
        }
    };

    private final Object tickLock = new Object();
    private long ticks;
    private final Path outputDir;

    ThreadedScenarioHost() {
        String dir = System.getProperty(PlaytestResults.DIR_PROPERTY);
        this.outputDir = dir == null || dir.isBlank() ? null : Path.of(dir);
    }

    /** Counts one client tick. Called on the client thread at the end of each tick. */
    void onClientTick() {
        synchronized (tickLock) {
            ticks++;
            tickLock.notifyAll();
        }
    }

    @Override
    public void waitTicks(int count) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(STALL_SECONDS);
        synchronized (tickLock) {
            long target = ticks + count;
            while (ticks < target) {
                long left = deadline - System.nanoTime();
                if (left <= 0) {
                    throw new IllegalStateException("the client did not tick for " + STALL_SECONDS + " s");
                }
                try {
                    tickLock.wait(TimeUnit.NANOSECONDS.toMillis(left) + 1);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("interrupted while waiting for client ticks", e);
                }
            }
        }
    }

    @Override
    public <T> T onClient(Function<Minecraft, T> action) {
        Minecraft minecraft = Minecraft.getInstance();
        return get(minecraft.submit(() -> action.apply(minecraft)), "the client thread runs a playtest step");
    }

    /** Runs {@code action} on the integrated server thread and returns its result. */
    static <T> T onServer(MinecraftServer server, Function<MinecraftServer, T> action) {
        return get(server.submit(() -> action.apply(server)), "the server thread runs a playtest step");
    }

    @Override
    public Image screenshot(String name) {
        Path file = outputDir().resolve(name + ".png");
        CompletableFuture<Image> shot = new CompletableFuture<>();
        int[] previous = onClient(client -> {
            Window window = client.getWindow();
            RenderTarget main = client.getMainRenderTarget();
            int[] size = {window.getWidth(), window.getHeight()};
            window.setWidth(SHOT_WIDTH);
            window.setHeight(SHOT_HEIGHT);
            main.resize(SHOT_WIDTH, SHOT_HEIGHT);
            client.gameRenderer.render(SHOT_DELTA, true);
            Screenshot.takeScreenshot(main, image -> {
                try (image) {
                    shot.complete(Image.of(image));
                } catch (Throwable e) {
                    shot.completeExceptionally(e);
                }
            });
            return size;
        });
        try {
            waitUntil(shot::isDone, SHOT_TICKS);
        } finally {
            onClient(client -> {
                client.getWindow().setWidth(previous[0]);
                client.getWindow().setHeight(previous[1]);
                client.getMainRenderTarget().resize(previous[0], previous[1]);
                return null;
            });
        }
        Image image = get(shot, "the screenshot " + name + " is read");
        image.write(file);
        return image;
    }

    @Override
    public Image windowScreenshot(String name) {
        Path file = outputDir().resolve(name + ".png");
        CompletableFuture<Image> shot = new CompletableFuture<>();
        onClient(client -> {
            client.gameRenderer.render(SHOT_DELTA, true);
            Screenshot.takeScreenshot(client.getMainRenderTarget(), image -> {
                try (image) {
                    shot.complete(Image.of(image));
                } catch (Throwable e) {
                    shot.completeExceptionally(e);
                }
            });
            return null;
        });
        waitUntil(shot::isDone, SHOT_TICKS);
        Image image = get(shot, "the screenshot " + name + " is read");
        image.write(file);
        return image;
    }

    @Override
    public void resizeWindow(int width, int height) {
        onClient(client -> {
            client.getWindow().setWidth(width);
            client.getWindow().setHeight(height);
            client.resizeDisplay();
            return null;
        });
    }

    @Override
    public void command(String command) {
        MinecraftServer server = onClient(Minecraft::getSingleplayerServer);
        if (server == null) {
            throw new IllegalStateException("no integrated server for the command " + command);
        }
        List<String> failures = onServer(server, s -> ScenarioCommands.run(s, onlyPlayer(s), command));
        ScenarioCommands.check(command, failures);
    }

    @Override
    public Path outputDir() {
        if (outputDir == null) {
            throw new IllegalStateException("system property " + PlaytestResults.DIR_PROPERTY + " is not set");
        }
        return outputDir;
    }

    @Override
    public String loader() {
        return "neoforge";
    }

    static ServerPlayer onlyPlayer(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.size() != 1) {
            throw new IllegalStateException("expected one player on the server, found " + players.size());
        }
        return players.getFirst();
    }

    /**
     * The result of {@code future}. An exception of the step is thrown again as it is, so an
     * {@link AssertionError} fails only its check. A step that does not finish within
     * {@link #STALL_SECONDS} stops the scenario.
     */
    static <T> T get(CompletableFuture<T> future, String what) {
        try {
            return future.get(STALL_SECONDS, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            if (e.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException(what + " failed", e.getCause());
        } catch (TimeoutException e) {
            throw new IllegalStateException("timed out after " + STALL_SECONDS + " s waiting until " + what, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while waiting until " + what, e);
        }
    }
}
