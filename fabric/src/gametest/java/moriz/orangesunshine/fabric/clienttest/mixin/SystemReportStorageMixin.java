package moriz.orangesunshine.fabric.clienttest.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.fabricmc.fabric.impl.client.gametest.util.DedicatedServerImplUtil;
import net.minecraft.SystemReport;

/**
 * Skips the storage lines of the system report while the client GameTest starts its in-process dedicated server
 * (ruling P4-R13). The server's {@code CrashReport.preload} builds a system report, and {@code putStorage} calls
 * {@code Files.getFileStore}, which on macOS lists every mount ({@code getfsstat}). While Time Machine mounts or
 * copies a backup that call can block for longer than the 10 s server start timeout of
 * {@code DedicatedServerImplUtil.start}. Only the client GameTest run sets {@code fabric.client.gametest}, and
 * {@code serverFuture} is set only while {@code start} waits for the server, so the client's own reports keep their
 * storage lines. Dev runs only: the gametest source set never reaches the release jar.
 */
@Mixin(SystemReport.class)
abstract class SystemReportStorageMixin {
    private static final boolean CLIENT_GAMETEST = System.getProperty("fabric.client.gametest") != null;

    @Inject(method = "putStorage", at = @At("HEAD"), cancellable = true)
    private void orangesunshine$skipStorageInTestServer(CallbackInfo ci) {
        if (CLIENT_GAMETEST && DedicatedServerImplUtil.serverFuture != null) {
            ci.cancel();
        }
    }
}
