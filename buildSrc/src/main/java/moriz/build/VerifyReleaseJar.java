package moriz.build;

import java.io.File;
import java.util.List;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

/** Fails the build if the release jar breaks a {@link JarVerifier} rule. */
public abstract class VerifyReleaseJar extends DefaultTask {
    /** The jar that ships. Wire it from the release jar task so this task runs after it. */
    @InputFile
    @PathSensitive(PathSensitivity.NAME_ONLY)
    public abstract RegularFileProperty getJar();

    @Input
    public abstract Property<JarVerifier.Loader> getLoader();

    @TaskAction
    public void verify() {
        File jar = getJar().get().getAsFile();
        List<String> problems = JarVerifier.verify(jar.toPath(), getLoader().get());
        if (!problems.isEmpty()) {
            throw new GradleException("Release jar " + jar.getName() + " failed verification:\n - "
                    + String.join("\n - ", problems));
        }
        getLogger().lifecycle("Release jar {} passed verification", jar.getName());
    }
}
