package moriz.orangesunshine.client.render.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import moriz.orangesunshine.client.render.fx.CompositeModules;
import moriz.orangesunshine.client.render.fx.LowResModules;
import moriz.orangesunshine.client.render.fx.TemporalModules;
import moriz.orangesunshine.client.render.fx.WarpModules;
import moriz.orangesunshine.effect.EffectKey;
import moriz.orangesunshine.effect.Effects;
import org.junit.jupiter.api.Test;

/**
 * The flat module registry (ruling P4-R9 C2): one module per screen pass class of each key, registered in
 * {@link ShaderModules#all()}. {@code visual/breakthrough} gets its modules in Task 15b.
 */
class ShaderModulesTest {
    /** The pass bits that name a module class: F1, F2, the L chain and F3. */
    private static final int CLASS_BITS = PassPlan.WARP | PassPlan.COMPOSITE | PassPlan.LOWRES | PassPlan.TEMPORAL;

    @Test
    void moduleMasksMatchTheLibraryTable() {
        List<String> problems = new ArrayList<>();
        for (EffectKey key : Effects.all()) {
            if (key.equals(Effects.BREAKTHROUGH)) {
                continue;
            }
            int union = 0;
            for (ShaderModule module : ShaderModules.modulesOf(key)) {
                union |= module.passMask();
            }
            if (union != ShaderModules.passMaskOf(key)) {
                problems.add(key.id() + ": modules " + union + ", table " + ShaderModules.passMaskOf(key));
            }
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void oneModulePerPassClass() {
        for (EffectKey key : Effects.all()) {
            int classes = Integer.bitCount(ShaderModules.passMaskOf(key) & CLASS_BITS);
            List<ShaderModule> modules = key.equals(Effects.BREAKTHROUGH) ? List.of() : ShaderModules.modulesOf(key);
            assertEquals(key.equals(Effects.BREAKTHROUGH) ? 0 : classes, modules.size(), key.id().toString());
            for (ShaderModule module : modules) {
                assertEquals(1, Integer.bitCount(module.passMask() & CLASS_BITS), key.id() + " " + module.getClass().getSimpleName());
            }
        }
    }

    @Test
    void breakthroughHasNoModuleYet() {
        assertEquals(List.of(), ShaderModules.modulesOf(Effects.BREAKTHROUGH));
    }

    @Test
    void eachClassHoldsItsPass() {
        check(WarpModules.ALL, PassPlan.WARP);
        check(CompositeModules.ALL, PassPlan.COMPOSITE);
        check(LowResModules.ALL, PassPlan.LOWRES);
        check(TemporalModules.ALL, PassPlan.TEMPORAL);
        int total = WarpModules.ALL.length + CompositeModules.ALL.length + LowResModules.ALL.length + TemporalModules.ALL.length;
        assertEquals(total, ShaderModules.all().length);
    }

    private static void check(ShaderModule[] modules, int pass) {
        Set<EffectKey> keys = new HashSet<>();
        for (ShaderModule module : modules) {
            assertEquals(pass, module.passMask() & CLASS_BITS, module.getClass().getName());
            assertTrue(keys.add(module.key()), "two modules of " + module.key().id() + " in one class");
        }
    }
}
