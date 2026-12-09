"""Exercise a packaged addon on an isolated Forge or NeoForge dedicated server."""

import argparse
import contextlib
import hashlib
import json
import os
from pathlib import Path
import queue
import re
import shutil
import subprocess
import threading
import time


def link_or_copy(source, destination):
    try:
        os.link(source, destination)
    except OSError:
        shutil.copy2(source, destination)


def prepare_server(forge, eula, mods, output, java, loader):
    libraries = forge / "libraries"
    if output.is_relative_to(libraries):
        raise ValueError("Choose an output directory outside the installed Forge libraries")
    platform_args = "win_args.txt" if os.name == "nt" else "unix_args.txt"
    loader_path = "net/neoforged/neoforge" if loader == "neoforge" else "net/minecraftforge/forge"
    (args_file,) = (libraries / loader_path).glob(f"*/{platform_args}")
    if "eula=true" not in eula.read_text(encoding="utf-8-sig").splitlines():
        raise ValueError("Supply an existing accepted Minecraft server eula.txt")
    output.mkdir(parents=True, exist_ok=False)
    shutil.copytree(libraries, output / "libraries", copy_function=link_or_copy)
    shutil.copyfile(eula, output / "eula.txt")
    (output / "mods").mkdir()
    hashes = {}
    for mod in mods:
        if mod.name in hashes:
            raise ValueError(f"Duplicate mod filename: {mod.name}")
        installed = output / "mods" / mod.name
        shutil.copyfile(mod, installed)
        hashes[mod.name] = hashlib.sha256(installed.read_bytes()).hexdigest()
    (output / "mod-hashes.json").write_text(json.dumps(hashes, indent=2) + "\n", encoding="utf-8")
    if loader == "neoforge":
        pack = output / "world/datapacks/road_qa"
        functions = pack / "data/road_qa/function"
        functions.mkdir(parents=True)
        (pack / "pack.mcmeta").write_text('{"pack":{"pack_format":48,"description":"Road verification"}}')
        (functions / "ready.mcfunction").write_text("say RNR_TICKS_PASS\n")
    (output / "server.properties").write_text(
        "server-ip=127.0.0.1\nserver-port=0\nonline-mode=true\n"
        "view-distance=3\nsimulation-distance=3\nlevel-type=minecraft:flat\n"
        'generator-settings={"layers":[{"height":1,"block":"minecraft:bedrock"}],"biome":"minecraft:plains"}\n',
        encoding="ascii",
    )

    # A real dedicated-server launch uses the production mappings and the release JAR's manifest.
    command = [java, "-Xms512M", "-Xmx3G", "-Dmixin.debug.verbose=true",
               "@" + str(args_file.relative_to(forge)), "nogui"]
    return command


@contextlib.contextmanager
def dedicated_server(command, output, log_name):
    with (output / log_name).open("w", encoding="utf-8") as log:
        server = subprocess.Popen(command, cwd=output, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                  stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")
        lines = queue.Queue()

        def capture():
            for line in server.stdout:
                log.write(line)
                log.flush()
                lines.put(line)
            lines.put(None)

        reader = threading.Thread(target=capture)
        reader.start()

        def send(command):
            server.stdin.write(command + "\n")
            server.stdin.flush()

        def wait_for(pattern, timeout):
            end = time.monotonic() + timeout
            while time.monotonic() < end:
                try:
                    line = lines.get(timeout=max(0, end - time.monotonic()))
                except queue.Empty:
                    break
                if line is None:
                    raise RuntimeError(f"Server exited before {pattern}. See {log.name}")
                match = re.search(pattern, line)
                if match:
                    return match
            raise TimeoutError(f"Server did not report {pattern}. See {log.name}")

        try:
            wait_for(r"\bDone \([\d.,]+s\)!", 240)
            yield send, wait_for
        finally:
            if server.poll() is None:
                try:
                    send("stop")
                    server.wait(timeout=60)
                except (BrokenPipeError, OSError, subprocess.TimeoutExpired):
                    if server.poll() is None:
                        server.kill()
            server.wait()
            reader.join()
            with contextlib.suppress(OSError):
                server.stdin.close()
            server.stdout.close()
    if server.returncode:
        raise RuntimeError(f"Dedicated server exited with code {server.returncode}")


def check_interrupted_flow(command, output):
    config = output / "config/rnr_concrete_flow-server.toml"
    config.parent.mkdir(exist_ok=True)
    config.write_text("concreteSpreadIntervalTicks = 80\n", encoding="ascii")
    functions = output / "world/datapacks/road_qa/data/road_qa/function"
    # The stone floor remains in place. The block condition checks whether the
    # chunk is accessible without adding a chunk ticket or loading it on demand.
    (functions / "probe.mcfunction").write_text(
        "execute if block 8194 220 8196 minecraft:stone run scoreboard players add #loaded road_qa 1\n",
        encoding="ascii",
    )
    (functions / "monitor.mcfunction").write_text(
        "function road_qa:probe\n"
        "scoreboard players add #samples road_qa 1\n"
        "execute if score #samples road_qa matches ..849 run schedule function road_qa:monitor 1t\n"
        "execute if score #samples road_qa matches 850 run say RNR_MONITOR_DONE\n",
        encoding="ascii",
    )

    def poll(command, pattern, timeout=35):
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            send(command)
            try:
                wait_for(pattern, 0.5)
                return
            except TimeoutError:
                continue
        raise TimeoutError(f"Timed out waiting for {pattern} in {output}")

    def check_road(z, wet, label):
        conditions = " ".join(
            f"if block {8194 + i} 221 {z} rnr:" + ("wet_concrete_road" if i < wet else "base_course")
            for i in range(10)
        )
        poll(f"execute {conditions} run say {label}", rf"\[Server\] {label}\s*$")

    def start(z):
        send(f"fill 8194 221 {z} 8203 221 {z} rnr:base_course")
        wait_for(r"Successfully filled 10 block", 10)
        send(f"setblock 8194 221 {z} rnr:pouring_concrete_road")
        wait_for(r"Changed the block", 10)

    def advance(ticks):
        send(f"schedule function road_qa:ready {ticks}t")
        wait_for(r"\[Server\] RNR_TICKS_PASS\s*$", 30 + ticks / 10)

    def load_chunk():
        send("forceload add 8192 8192")
        poll("execute if loaded 8194 220 8196 run say RNR_CHUNK_READY", r"\[Server\] RNR_CHUNK_READY\s*$")

    with dedicated_server(command, output, "before-restart.log") as (send, wait_for):
        load_chunk()
        send("fill 8192 220 8192 8206 220 8206 minecraft:stone")
        wait_for(r"Successfully filled 225 block", 15)
        start(8196)
        check_road(8196, 2, "RNR_STOP_AT_TWO")
        # Exiting this session sends stop, waits for world save and process exit.

    with dedicated_server(command, output, "after-restart.log") as (send, wait_for):
        # The fixture's forceload ticket survives the restart.
        advance(200)
        check_road(8196, 2, "RNR_RESTART_PASS")
        send("scoreboard objectives add road_qa dummy")
        send("scoreboard players set #loaded road_qa 0")
        send("function road_qa:probe")
        send("execute if score #loaded road_qa matches 1 run say RNR_PROBE_CONTROL")
        wait_for(r"\[Server\] RNR_PROBE_CONTROL\s*$", 10)
        start(8200)
        check_road(8200, 2, "RNR_UNLOAD_AT_TWO")
        send("forceload remove 8192 8192")
        poll("data get block 8194 221 8200", r"(?i)position is not loaded")
        send("scoreboard players set #loaded road_qa 0")
        send("scoreboard players set #samples road_qa 0")
        send("function road_qa:monitor")
        wait_for(r"\[Server\] RNR_MONITOR_DONE\s*$", 100)
        send("execute if score #loaded road_qa matches 0 run say RNR_UNLOADED_850")
        wait_for(r"\[Server\] RNR_UNLOADED_850\s*$", 10)
        load_chunk()
        advance(100)
        check_road(8200, 2, "RNR_RELOAD_PASS")
        # Same chunk, same fixture geometry, uninterrupted flow must reach its end.
        start(8204)
        advance(840)
        check_road(8204, 10, "RNR_UNINTERRUPTED_PASS")
    print(f"PASS: restart, 850 unloaded samples, chunk reload and uninterrupted control. Evidence: {output}")


def check_server(forge, eula, mods, output, java, loader="forge", interrupted_flow=False, config_restart=False,
                 road_layouts=False):
    if (interrupted_flow or config_restart) and loader != "neoforge":
        raise ValueError("The selected fixture uses NeoForge 1.21.1 datapack syntax")
    command = prepare_server(forge, eula, mods, output, java, loader)
    if road_layouts:
        from road_layouts import check_road_layouts

        check_road_layouts(command, output, loader, dedicated_server)
        return
    if config_restart:
        from neoforge_config_restart import check_config_restart

        check_config_restart(command, output, dedicated_server)
        return
    if interrupted_flow:
        check_interrupted_flow(command, output)
        return
    pack = output / "world/datapacks/road_qa"
    with dedicated_server(command, output, "console.log") as (send, wait_for):
        def game_time():
            send("time query gametime")
            return int(wait_for(r"The game time is (\d+)", 15).group(1))

        def prepare_barrel(x, powder):
            send(f"setblock {x} 221 4 tfc:wood/barrel/oak")
            wait_for(r"Changed the block", 15)
            inventory = ('{inventory:{tank:{Fluid:{id:"minecraft:water",amount:9000}},'
                         'inventory:{Size:3,Items:[{Slot:0,id:"minecraft:water_bucket",count:1},'
                         '{Slot:2,id:"rnr:concrete_powder",count:' + str(powder) + '}]}}}')
            send(f"data merge block {x} 221 4 " + inventory)
            wait_for(r"Modified block data", 15)

        send("forceload add 0 0 31 4")
        # Loading the two test chunks is asynchronous. The fill confirmation also
        # proves that the console command ran in a ticking, writable test world.
        for _ in range(20):
            send("fill 0 220 0 31 220 4 minecraft:stone")
            try:
                wait_for(r"Successfully filled 160 block", 1)
                break
            except TimeoutError:
                continue
        else:
            raise RuntimeError("Could not place the stone test floor")
        send("fill 1 221 2 30 221 2 rnr:base_course")
        wait_for(r"Successfully filled 30 block", 15)
        send("setblock 1 221 2 rnr:pouring_concrete_road")
        wait_for(r"Changed the block", 15)
        if loader == "neoforge":
            for x, powder in ((2, 32), (6, 64)):
                prepare_barrel(x, powder)
        # Give even a faulty implementation enough time to overfill all 30 blocks.
        # Checking the first instant at which 25 are wet can miss an extra wave.
        if loader == "neoforge":
            send("schedule function road_qa:ready 320t")
            wait_for(r"\[Server\] RNR_TICKS_PASS\s*$", 90)
        else:
            finish_tick = game_time() + 320
            deadline = time.monotonic() + 90
            while game_time() < finish_tick:
                if time.monotonic() >= deadline:
                    raise TimeoutError("Server did not tick through the road fixture")
                time.sleep(1)
        conditions = " ".join(
            f"if block {x} 221 2 rnr:" + ("wet_concrete_road" if x <= 25 else "base_course")
            for x in range(1, 31)
        )
        send(f"execute {conditions} run say RNR_ROAD_PASS")
        wait_for(r"\[Server\] RNR_ROAD_PASS\s*$", 10)
        if loader == "neoforge":
            for x, amount, leftover in ((2, 6400, 0), (6, 10000, 14)):
                pos = f"{x} 221 4"
                send(f"execute if data block {pos} inventory.tank.Fluid"
                     f'{{id:"rnr:concrete",amount:{amount}}} run say RNR_FLUID_PASS')
                wait_for(r"\[Server\] RNR_FLUID_PASS\s*$", 10)
                ingredient = f'data block {pos} inventory.inventory.Items[{{id:"rnr:concrete_powder"'
                condition = f"if {ingredient},count:{leftover}}}]" if leftover else f"unless {ingredient}}}]"
                send(f"execute {condition} run say RNR_POWDER_PASS")
                wait_for(r"\[Server\] RNR_POWDER_PASS\s*$", 10)
            # Exercise the live recipe cache using a distinct ratio after /reload.
            replacement = pack / "data/rnr/recipe/barrel/concrete_from_powder.json"
            replacement.parent.mkdir(parents=True)
            replacement.write_text(json.dumps({
                "type": "tfc:barrel_instant",
                "input_item": {"count": 1, "item": "rnr:concrete_powder"},
                "input_fluid": {"amount": 250, "fluid": "minecraft:water"},
                "output_fluid": {"amount": 250, "id": "rnr:concrete"},
            }), encoding="utf-8")
            send("reload")
            wait_for(r"Loaded \d+ advancements", 90)
            prepare_barrel(10, 8)
            send("schedule function road_qa:ready 40t")
            wait_for(r"\[Server\] RNR_TICKS_PASS\s*$", 30)
            send('execute if data block 10 221 4 inventory.tank.Fluid{id:"rnr:concrete",amount:2000}'
                 ' unless data block 10 221 4 inventory.inventory.Items[{id:"rnr:concrete_powder"}]'
                 ' run say RNR_RELOAD_PASS')
            wait_for(r"\[Server\] RNR_RELOAD_PASS\s*$", 10)
    transcript = (output / "console.log").read_text(encoding="utf-8")
    mixins = ["PouringConcretePathBlockMixin", "InstantBarrelRecipeMixin", "LandslideRecipeMixin"]
    if loader == "neoforge":
        mixins.extend(("ConcreteBucketMixin", "BucketSourcePlacementMixin"))
    for mixin in mixins:
        if f"Mixing {mixin} from rnr_concrete_flow.mixins.json" not in transcript:
            raise RuntimeError(f"Missing production mixin application in console.log: {mixin}")
    print(f"PASS: production server started, road verified, clean shutdown. Evidence: {output}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--forge", required=True, type=Path, help="Standalone loader server installation")
    parser.add_argument("--loader", choices=("forge", "neoforge"), default="forge")
    modes = parser.add_mutually_exclusive_group()
    modes.add_argument("--interrupted-flow", action="store_true", help="Check restart and chunk unload on NeoForge")
    modes.add_argument("--config-restart", action="store_true", help="Check NeoForge server config across restarts")
    modes.add_argument("--road-layouts", action="store_true", help="Check road widths, turns, steps and barriers")
    parser.add_argument("--eula", required=True, type=Path, help="Existing accepted server eula.txt")
    parser.add_argument("--output", required=True, type=Path, help="New directory for an isolated world and logs")
    parser.add_argument("--java", default="java", help="Java executable for the selected loader")
    parser.add_argument("mods", nargs="+", type=Path, help="Release addon, RNR, TFC and Patchouli JARs")
    args = parser.parse_args()
    check_server(args.forge.resolve(), args.eula, args.mods, args.output.resolve(), args.java, args.loader,
                 args.interrupted_flow, args.config_restart, args.road_layouts)
