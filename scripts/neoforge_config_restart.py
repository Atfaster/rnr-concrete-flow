"""In-world checks for the four NeoForge server config values across restarts."""

import uuid


def check_config_restart(command, output, dedicated_server):
    functions = output / "world/datapacks/road_qa/data/road_qa/function"
    samples = ["scoreboard players add #tick road_clock 1"]
    samples.extend(
        f"execute unless data storage road_qa:timing wave{x} if block {x} 221 2 rnr:wet_concrete_road "
        f"store result storage road_qa:timing wave{x} int 1 run scoreboard players get #tick road_clock"
        for x in range(1, 5)
    )
    samples.append("execute unless data storage road_qa:timing wave4 run schedule function road_qa:sample 1t")
    (functions / "sample.mcfunction").write_text("\n".join(samples) + "\n", encoding="ascii")
    setup = [
        "fill 0 216 0 31 224 15 minecraft:air",
        "fill 0 220 0 31 220 4 minecraft:stone",
        "fill 1 221 2 30 221 2 rnr:base_course",
        "setblock 8 221 4 tfc:wood/barrel/oak",
        'data merge block 8 221 4 {inventory:{tank:{Fluid:{id:"minecraft:water",amount:9000}},'
        'inventory:{Size:3,Items:[{Slot:0,id:"minecraft:water_bucket",count:1},'
        '{Slot:2,id:"rnr:concrete_powder",count:32}]}}}',
    ]
    for x, block in ((5, "rnr:wet_concrete_road"), (12, "tfc:sand/yellow")):
        setup.extend([
            f"fill {x-2} 216 9 {x+2} 216 13 minecraft:stone",
            f"fill {x} 217 11 {x} 221 11 minecraft:stone",
            f"setblock {x-1} 222 11 minecraft:stone",
            f"setblock {x+1} 222 11 minecraft:stone",
            f"setblock {x} 222 11 {block}",
        ])
    (functions / "setup.mcfunction").write_text("\n".join(setup) + "\n", encoding="ascii")
    start = [
        "setblock 6 222 11 minecraft:air",
        "setblock 13 222 11 minecraft:air",
        "setblock 1 221 2 rnr:pouring_concrete_road",
        "scoreboard players set #tick road_clock 0",
        *[f"data remove storage road_qa:timing wave{x}" for x in range(1, 5)],
        "schedule function road_qa:sample 1t",
        "schedule function road_qa:ready 820t",
    ]
    (functions / "start.mcfunction").write_text("\n".join(start) + "\n", encoding="ascii")

    world_id = uuid.uuid4().hex
    config = output / "config/rnr_concrete_flow-server.toml"
    stages = [
        ("defaults", True, 10, True, True),
        ("stock-flow", False, 30, True, True),
        ("slow-waves", True, 30, False, True),
        ("stock-mixing", True, 10, True, False),
    ]
    for index, (stage, flow, interval, support, mixing) in enumerate(stages):
        if index:
            config.write_text(
                f"enableConnectedConcreteFlow = {str(flow).lower()}\n"
                f"concreteSpreadIntervalTicks = {interval}\n"
                f"enableSingleSideRnrRoadSupport = {str(support).lower()}\n"
                f"enablePartialConcreteMixing = {str(mixing).lower()}\n", encoding="ascii")

        with dedicated_server(command, output, stage + ".log") as (send, wait_for):
            def confirm(conditions, label):
                marker = "RNR_CONFIG_" + label
                send(f"execute {conditions} run say {marker}")
                wait_for(rf"\[Server\] {marker}\s*$", 10)

            if index == 0:
                send("scoreboard objectives add road_clock dummy")
                send(f'data modify storage road_qa:world token set value "{world_id}"')
                send("forceload add 0 0 31 15")
            confirm(f'if data storage road_qa:world {{token:"{world_id}"}}', "WORLD")
            for _ in range(30):
                send("execute if loaded 0 220 0 if loaded 31 220 15 run say RNR_CHUNKS_READY")
                try:
                    wait_for(r"\[Server\] RNR_CHUNKS_READY\s*$", 1)
                    break
                except TimeoutError:
                    continue
            else:
                raise RuntimeError("Test chunks did not load")
            send("function road_qa:setup")
            confirm("if block 5 222 11 rnr:wet_concrete_road if block 12 222 11 tfc:sand/yellow", "SETUP")
            send("function road_qa:start")
            send("tick sprint 825t")
            wait_for(r"\[Server\] RNR_TICKS_PASS\s*$", 90)
            wet = 25 if flow else 4
            confirm(" ".join(f"if block {x} 221 2 rnr:" + ("wet_concrete_road" if x <= wet else "base_course")
                             for x in range(1, 31)), "ROAD")
            ticks = []
            for x in range(1, 5):
                send(f"data get storage road_qa:timing wave{x}")
                ticks.append(int(wait_for(r"has the following contents: (\d+)\s*$", 10).group(1)))
            expected = interval if flow else 10
            if any(b - a != expected for a, b in zip(ticks, ticks[1:])):
                raise AssertionError(f"{stage}: expected {expected} ticks between waves, observed {ticks}")
            confirm("if block 4 222 11 minecraft:stone if block 5 221 11 minecraft:stone "
                    "if block 6 222 11 minecraft:air if block 12 222 11 minecraft:air "
                    + "if block 5 222 11 " + ("rnr:wet_concrete_road" if support else "minecraft:air"), "SUPPORT")
            # Locate the material after it landed on the catch floor. TFC chooses the direction.
            for x, landed in [(12, "tfc:sand/yellow")] + ([] if support else [(5, "rnr:base_course")]):
                for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    send(f"execute if block {x+dx} 217 {11+dz} {landed} run say RNR_LANDED_{x}")
                wait_for(rf"\[Server\] RNR_LANDED_{x}\s*$", 10)
            fluid = 'id:"rnr:concrete",amount:6400' if mixing else 'id:"minecraft:water",amount:10000'
            powder = ('unless data block 8 221 4 inventory.inventory.Items[{id:"rnr:concrete_powder"}]' if mixing
                      else 'if data block 8 221 4 inventory.inventory.Items[{id:"rnr:concrete_powder",count:32}]')
            confirm(f"if data block 8 221 4 inventory.tank.Fluid{{{fluid}}} {powder}", "BARREL")
        print(f"PASS {stage}: {wet}/30 wet, wave ticks {ticks}, support={support}, mixing={mixing}", flush=True)
