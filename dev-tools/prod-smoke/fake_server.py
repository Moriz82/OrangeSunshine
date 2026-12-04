"""A stand-in dedicated server for test_prod_server_smoke.py.

It prints a Fabric-style start log and "Done (", then answers the console commands that
prod_server_smoke.py sends. Every received command is appended to the file named by
--commands. Options make it misbehave in one way each.
"""

import argparse
import sys


def say(text, level="INFO"):
    print(f"[14:02:09] [Server thread/{level}]: {text}", flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--commands", required=True)
    parser.add_argument("--ticks-per-query", type=int, default=60)
    parser.add_argument("--exception-after-summon", action="store_true")
    parser.add_argument("--worker-keeps-job", action="store_true")
    # The server ignores the worker's VillagerData and spawns a plain villager.
    parser.add_argument("--worker-plain", action="store_true")
    parser.add_argument("--no-time", action="store_true")
    parser.add_argument("--error-on-stop", action="store_true")
    parser.add_argument("--no-done", action="store_true")
    args = parser.parse_args()

    print("[14:02:01] [main/INFO]: Loading Minecraft 1.21.11 with Fabric Loader 0.20.1", flush=True)
    if args.no_done:
        sys.exit(1)
    say('Done (1.234s)! For help, type "help"')

    gametime = 17
    summons = 0
    for line in sys.stdin:
        command = line.strip()
        with open(args.commands, "a", encoding="utf-8") as log:
            log.write(command + "\n")
        if command.startswith("forceload add"):
            say("Marked chunk [0, 0] in minecraft:overworld to be force loaded")
        elif command.startswith("summon minecraft:villager"):
            # The game names a villager with a profession after the profession.
            farmer = "minecraft:farmer" in command and not args.worker_plain
            say("Summoned new Farmer" if farmer else "Summoned new Villager")
            summons += 1
            if summons == 2 and args.exception_after_summon:
                say("[STDERR]: java.lang.IllegalStateException: villager brain")
        elif command == "time query gametime":
            if not args.no_time:
                say(f"The time is {gametime}")
                gametime += args.ticks_per_query
        elif command.startswith("data get entity"):
            profession = "minecraft:farmer" if args.worker_keeps_job else "minecraft:none"
            say(f'Villager has the following entity data: "{profession}"')
        elif command == "stop":
            say("Stopping the server")
            if args.error_on_stop:
                say("Failed to save the level", level="ERROR")
            sys.exit(0)


if __name__ == "__main__":
    main()
