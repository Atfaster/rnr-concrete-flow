"""Verify road widths and routing on a packaged Forge or NeoForge server."""

import json


def check_road_layouts(command, output, loader, dedicated_server):
    pack = output / "world/datapacks/road_qa"
    folder = "function" if loader == "neoforge" else "functions"
    functions = pack / "data/road_qa" / folder
    functions.mkdir(parents=True, exist_ok=True)
    (pack / "pack.mcmeta").write_text(json.dumps({"pack": {
        "pack_format": 48 if loader == "neoforge" else 15, "description": "Road layout verification"
    }}), encoding="ascii")

    base = "rnr:base_course"
    wet = "rnr:wet_concrete_road"
    setup = ["fill 8 217 0 43 220 30 minecraft:stone"]
    origins = []
    before, after = {}, {}
    # Each rectangle has 30 foundations. Exactly 25 fall within the chosen
    # Manhattan radius, so the expected set does not depend on tie breaking.
    for width, z, radius in ((1, 2, 24), (2, 7, 12), (3, 13, 8)):
        length = 30 // width
        start_z = z + width // 2
        origins.append((12, 221, start_z))
        setup.append(f"fill 12 221 {z} {11 + length} 221 {z + width - 1} {base}")
        for dx in range(length):
            for lane in range(z, z + width):
                pos = (12 + dx, 221, lane)
                before[pos] = base
                after[pos] = wet if dx + abs(lane - start_z) <= radius else base

    # Make two supported terraces east of the turn, with air above each step.
    setup.extend(["fill 16 220 27 22 220 29 minecraft:air",
                  "fill 17 219 27 22 219 29 minecraft:air"])
    path = [(12, 221, 25), (13, 221, 25), (14, 221, 25), (15, 221, 25),
            (15, 221, 26), (15, 221, 27), (16, 220, 27), (17, 219, 27), (18, 219, 27)]
    origins.append(path[0])
    # Dry probes: diagonal from the origin, above a wall, beyond a gap, behind a wall.
    isolated = [(11, 221, 24), (16, 222, 25), (13, 221, 23), (20, 219, 27)]
    for pos in path + isolated:
        x, y, z = pos
        setup.append(f"setblock {x} {y} {z} {base}")
        before[pos] = base
        after[pos] = wet if pos in path else base
    # Retaining blocks keep the uphill probe and both terrace edges stable
    # as adjacent foundations turn wet and trigger TFC neighbor updates.
    for x, y, z in [(16, 221, 25), (19, 219, 27),
                    (16, 221, 24), (16, 222, 24), (17, 221, 25), (17, 222, 25),
                    (14, 221, 27), (15, 221, 28), (16, 220, 26), (16, 220, 28)]:
        setup.append(f"setblock {x} {y} {z} minecraft:stone")
        before[x, y, z] = after[x, y, z] = "minecraft:stone"
    before[13, 221, 24] = after[13, 221, 24] = "minecraft:air"

    def checks(states, phase):
        lines = [f"execute unless block {x} {y} {z} {block} run say RNR_LAYOUT_FAIL {phase} {x} {y} {z} {block}"
                 for (x, y, z), block in states.items()]
        return lines + [f"say RNR_LAYOUT_DONE {phase}"]

    start = [f"setblock {x} {y} {z} rnr:pouring_concrete_road" for x, y, z in origins]
    files = {"layout_setup": setup + ["schedule function road_qa:layout_settled 40t"],
             "layout_settled": checks(before, "setup"),
             "layout_start": start + ["schedule function road_qa:layout_result 320t"],
             "layout_result": checks(after, "result")}
    for name, lines in files.items():
        (functions / (name + ".mcfunction")).write_text("\n".join(lines) + "\n", encoding="ascii")

    with dedicated_server(command, output, "road-layouts.log") as (send, wait_for):
        send("forceload add 8 0 43 30")
        for _ in range(30):
            send("execute if loaded 8 220 0 if loaded 24 220 0 if loaded 43 220 0 "
                 "if loaded 8 220 30 if loaded 24 220 30 if loaded 43 220 30 run say RNR_LAYOUT_READY")
            try:
                wait_for(r"RNR_LAYOUT_READY\s*$", 1)
                break
            except TimeoutError:
                continue
        else:
            raise RuntimeError("The six road fixture chunks did not load")
        for function, phase in (("layout_setup", "setup"), ("layout_start", "result")):
            send(f"function road_qa:{function}")
            match = wait_for(rf"RNR_LAYOUT_(FAIL|DONE) {phase}\b(.*)$", 90)
            if match.group(1) == "FAIL":
                raise AssertionError(f"{phase}: unexpected block, expected {match.group(2).strip()}")
    print(f"PASS: three road widths and stepped turn across loaded chunk borders. Evidence: {output}")
