package moriz.orangesunshine.client.render.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class UberLayoutTest {
    @Test
    void layoutMatchesStd140() {
        assertEquals(16, UberLayout.Composite.TINT_COLOR);
        assertEquals(336, UberLayout.COMPOSITE_SIZE);
        assertEquals(208, UberLayout.WARP_SIZE);
        assertEquals(192, UberLayout.Warp.BREATHE_TARGET);
        assertEquals(144, UberLayout.VIEW_SIZE);
        assertEquals(64, UberLayout.TEMPORAL_SIZE);
        assertEquals(32, UberLayout.LOWRES_SIZE);
        assertEquals(128, UberLayout.View.CAMERA_POS_FRAC);
        assertEquals(0, UberLayout.Composite.TINT_COLOR % 16);
        assertEquals(16, UberLayout.Warp.DRIFT_AMP);
        assertEquals(80, UberLayout.Warp.SYM_TILE_LEVEL);
        assertEquals(36, UberLayout.Composite.SHIFT_PHASE);
        assertEquals(64, UberLayout.View.INV_VIEW_PROJ);
    }

    @Test
    void layoutNamesFollowLibrary() {
        assertEquals("SymTileLevel", UberLayout.fieldsOf("OsWarp").get(20));
        assertEquals("ShiftPhase", UberLayout.fieldsOf("OsComposite").get(6)); // TintColor is one vec4 field
        assertEquals("TunnelAngle", UberLayout.fieldsOf("OsComposite").get(78));
        assertEquals(49, UberLayout.fieldsOf("OsWarp").size());
        assertEquals("BreatheTarget", UberLayout.fieldsOf("OsWarp").get(48));
        assertEquals(81, UberLayout.fieldsOf("OsComposite").size());
        assertEquals(15, UberLayout.fieldsOf("OsTemporal").size()); // slot 15 is padding (N4)
        assertEquals(8, UberLayout.fieldsOf("OsLowRes").size());
        assertEquals(List.of("ViewProj", "InvViewProj", "CameraPosFrac", "FarPlane"), UberLayout.fieldsOf("OsView"));
        assertThrows(IllegalArgumentException.class, () -> UberLayout.fieldsOf("OsNothing"));
    }

    /** Builds every block field by field with the vanilla std140 calculator and checks each named offset constant. */
    @Test
    void everyOffsetMatchesStd140SizeCalculator() throws ReflectiveOperationException {
        // 49 floats end at 196. The buffer rounds the block to 208.
        assertEquals(196, check("OsWarp", UberLayout.Warp.class));
        assertEquals(UberLayout.COMPOSITE_SIZE, check("OsComposite", UberLayout.Composite.class));
        // 15 floats end at 60. The buffer keeps the 16th float as padding.
        assertEquals(60, check("OsTemporal", UberLayout.Temporal.class));
        assertEquals(UberLayout.LOWRES_SIZE, check("OsLowRes", UberLayout.LowRes.class));
        assertEquals(UberLayout.VIEW_SIZE, check("OsView", UberLayout.View.class));
    }

    @Test
    void blockSizesFromVanillaCalculator() {
        Std140SizeCalculator warp = new Std140SizeCalculator();
        for (int k = 0; k < 49; k++) {
            warp.putFloat();
        }
        assertEquals(208, warp.align(16).get());

        Std140SizeCalculator composite = new Std140SizeCalculator();
        composite.putFloat().putFloat().putFloat().putFloat().putVec4();
        for (int k = 0; k < 76; k++) {
            composite.putFloat();
        }
        assertEquals(336, composite.align(16).get());

        Std140SizeCalculator temporal = new Std140SizeCalculator();
        for (int k = 0; k < 15; k++) {
            temporal.putFloat();
        }
        assertEquals(64, temporal.align(16).get());

        Std140SizeCalculator lowRes = new Std140SizeCalculator();
        for (int k = 0; k < 8; k++) {
            lowRes.putFloat();
        }
        assertEquals(32, lowRes.align(16).get());

        // The vanilla calculator rounds a vec3 up to 16 bytes. In GLSL std140 the float after a vec3 fills its fourth
        // slot, so vec3 CameraPosFrac plus float FarPlane is one 16-byte slot, the size of a vec4.
        Std140SizeCalculator view = new Std140SizeCalculator();
        view.putMat4f().putMat4f();
        assertEquals(128, view.get());
        view.putVec4();
        assertEquals(144, view.align(16).get());
    }

    /** Returns the end offset of the last field. */
    private static int check(String block, Class<?> constants) throws ReflectiveOperationException {
        Std140SizeCalculator calc = new Std140SizeCalculator();
        Set<String> seen = new HashSet<>();
        String previous = null;
        for (String name : UberLayout.fieldsOf(block)) {
            int offset;
            if (name.equals("TintColor")) {
                offset = calc.align(16).get();
                calc.putVec4();
            } else if (name.equals("ViewProj") || name.equals("InvViewProj")) {
                offset = calc.align(16).get();
                calc.putMat4f();
            } else if (name.equals("CameraPosFrac")) {
                offset = calc.align(16).get();
                // std140 vec3: 16-byte alignment, 12 bytes. The vanilla calculator would round it to 16 (see above).
                calc.putFloat().putFloat().putFloat();
            } else {
                offset = calc.align(4).get();
                calc.putFloat();
            }
            Field field = constants.getField(constantName(name));
            assertNotNull(field);
            assertEquals(offset, field.getInt(null), block + "." + name + " after " + previous);
            assertEquals(true, seen.add(name), "duplicate field " + name);
            previous = name;
        }
        assertEquals(seen.size(), constants.getFields().length, block + " has a constant without a field");
        return calc.get();
    }

    private static String constantName(String glslName) {
        return glslName.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(java.util.Locale.ROOT);
    }
}
