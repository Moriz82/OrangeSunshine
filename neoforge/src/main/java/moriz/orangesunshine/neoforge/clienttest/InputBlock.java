package moriz.orangesunshine.neoforge.clienttest;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCharCallback;
import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.lwjgl.glfw.GLFWDropCallback;
import org.lwjgl.glfw.GLFWKeyCallback;
import org.lwjgl.glfw.GLFWMouseButtonCallback;
import org.lwjgl.glfw.GLFWScrollCallback;
import org.lwjgl.glfw.GLFWWindowFocusCallback;

import moriz.orangesunshine.OrangeSunshine;

/**
 * Ignores the keyboard, the mouse and the window focus while a client test scenario runs. The test window opens on the
 * desktop of the person at the machine, and an Escape key press in it opens the pause screen, which pauses the
 * integrated server and stops the scenario (Plan 4 Task 8, NeoForge runs 2 and 5). The Fabric client game tests
 * already ignore real input. Every method runs on the render thread. Test code only.
 */
final class InputBlock {
    private final long window;
    private GLFWKeyCallback key;
    private GLFWCharCallback character;
    private GLFWCursorPosCallback cursor;
    private GLFWMouseButtonCallback button;
    private GLFWScrollCallback scroll;
    private GLFWDropCallback drop;
    private GLFWWindowFocusCallback focus;

    InputBlock(long window) {
        this.window = window;
    }

    /** Takes the game's callbacks off the window. An ignored Escape key press and a focus change go to the log. */
    void engage() {
        key = GLFW.glfwSetKeyCallback(window, (handle, code, scancode, action, mods) -> {
            // No other key: the log never holds what a person types.
            if (code == GLFW.GLFW_KEY_ESCAPE && action == GLFW.GLFW_PRESS) {
                OrangeSunshine.LOGGER.info("[playtest] ignored an Escape key press in the test window");
            }
        });
        focus = GLFW.glfwSetWindowFocusCallback(window, (handle, focused) ->
                OrangeSunshine.LOGGER.info("[playtest] ignored a window focus change: focused {}", focused));
        character = GLFW.glfwSetCharCallback(window, null);
        cursor = GLFW.glfwSetCursorPosCallback(window, null);
        button = GLFW.glfwSetMouseButtonCallback(window, null);
        scroll = GLFW.glfwSetScrollCallback(window, null);
        drop = GLFW.glfwSetDropCallback(window, null);
    }

    /** Puts the game's callbacks back and frees the ones of {@link #engage}. */
    void release() {
        GLFWKeyCallback ownKey = GLFW.glfwSetKeyCallback(window, key);
        GLFWWindowFocusCallback ownFocus = GLFW.glfwSetWindowFocusCallback(window, focus);
        GLFW.glfwSetCharCallback(window, character);
        GLFW.glfwSetCursorPosCallback(window, cursor);
        GLFW.glfwSetMouseButtonCallback(window, button);
        GLFW.glfwSetScrollCallback(window, scroll);
        GLFW.glfwSetDropCallback(window, drop);
        if (ownKey != null) {
            ownKey.free();
        }
        if (ownFocus != null) {
            ownFocus.free();
        }
    }

    /** Sends an Escape key press and release to the callback that the window has now, as GLFW does for a real one. */
    static void pressEscape(long window) {
        GLFWKeyCallback current = GLFW.glfwSetKeyCallback(window, null);
        GLFW.glfwSetKeyCallback(window, current);
        if (current != null) {
            current.invoke(window, GLFW.GLFW_KEY_ESCAPE, 0, GLFW.GLFW_PRESS, 0);
            current.invoke(window, GLFW.GLFW_KEY_ESCAPE, 0, GLFW.GLFW_RELEASE, 0);
        }
    }
}
