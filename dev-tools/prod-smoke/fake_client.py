"""A stand-in Minecraft client for test_prod_client_smoke.py.

It prints a Fabric-style client log with every marker and the world join, then waits for
SIGTERM, as the real client does. Options make it misbehave in one way each.
"""

import argparse
import signal
import sys
import time

START = (
    "[19:31:40] [main/INFO]: Loading Minecraft 1.21.11 with Fabric Loader 0.20.1",
    "[19:31:44] [Render thread/INFO]: [OrangeSunshine] RENDERERS_OK",
    "[19:31:44] [Render thread/INFO]: [OrangeSunshine] PARTICLES_OK",
    "[19:31:44] [Render thread/INFO]: [OrangeSunshine] SHADERS_OK",
    "[19:31:44] [Render thread/INFO]: [OrangeSunshine] CLIENT_SMOKE_OK",
    "[19:31:47] [Render thread/INFO]: [OrangeSunshine] Post-effect shader pipeline: 9 of 9 shaders loaded",
    "[19:31:47] [Render thread/INFO]: [OrangeSunshine] ENTITY_RENDERER_CHECK_OK 2 entity types have a renderer",
)
JOIN = "[19:31:55] [Server thread/INFO]: Smoke joined the game"


def say(text):
    print(text, flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--fail-marker", action="store_true")
    parser.add_argument("--stderr-exception", action="store_true")
    parser.add_argument("--exit-early", action="store_true")
    parser.add_argument("--no-join", action="store_true")
    parser.add_argument("--error-on-stop", action="store_true")
    args = parser.parse_args()

    def on_sigterm(signum, frame):
        say("[19:32:10] [Client Shutdown Thread/INFO]: fake client got SIGTERM")
        if args.error_on_stop:
            say("[19:32:10] [Server thread/ERROR]: Failed to save the level")
        sys.exit(143)

    signal.signal(signal.SIGTERM, on_sigterm)
    for line in START:
        say(line)
    if args.fail_marker:
        say("[19:31:48] [Render thread/ERROR]: [OrangeSunshine] ENTITY_RENDERER_CHECK_FAIL no renderer for [orangesunshine:x]")
    if args.stderr_exception:
        say("[19:31:48] [Render thread/INFO]: [STDERR]: java.lang.NullPointerException: renderer")
    if args.exit_early:
        sys.exit(1)
    if not args.no_join:
        say(JOIN)
    while True:
        time.sleep(0.1)


if __name__ == "__main__":
    main()
