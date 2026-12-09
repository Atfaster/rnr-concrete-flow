"""Stage the three sneak-click GameTests in a fresh Gradle project without the addon."""

import argparse
from pathlib import Path
import re
import shutil


ROOT = Path(__file__).resolve().parents[1]
PACKAGE = Path("io/github/atfaster/rnrconcreteflow/gametest")
TEMPLATE = ROOT / "src/gameTest/resources/data/rnr_concrete_flow/structures/road.nbt"


def gradle_block(text, name):
    # The control uses the upstream repositories and dependencies of the project under test.
    match = re.search(rf"^{name} \{{\n(.*?)^\}}$", text, re.MULTILINE | re.DOTALL)
    if match is None:
        raise ValueError(f"Cannot locate the top-level Gradle {name} block")
    return match.group(1)


def prepare(output, loader):
    neo = loader == "neoforge"
    project = ROOT / "neoforge" if neo else ROOT
    original = (project / "build.gradle").read_text(encoding="utf-8")
    plugin = next(line.strip() for line in original.splitlines() if line.strip().startswith("id 'net."))
    dependencies = [line for line in gradle_block(original, "dependencies").splitlines()
                    if line.strip().startswith(("minecraft ", "implementation ", "runtimeOnly "))]
    if neo:
        version = re.search(r"^    version = ('[^']+')$", gradle_block(original, "neoForge"), re.MULTILINE)
        if version is None:
            raise ValueError("Cannot locate the NeoForge version")
        run = """neoForge {
    version = NEO_VERSION
    runs {
        gameTestServer {
            type = 'gameTestServer'
            gameDirectory = file("run/stock/${providers.gradleProperty('tfc_file').getOrElse('default')}")
            systemProperty 'neoforge.enabledGameTestNamespaces', 'rnr_concrete_flow'
        }
    }
    mods { sneak_qa { sourceSet sourceSets.main } }
}
""".replace("NEO_VERSION", version.group(1))
    else:
        run = """minecraft {
    mappings channel: 'official', version: minecraft_version
    runs {
        gameTestServer {
            workingDirectory project.file("run/stock/${rnr_curse_file}-${tfc_curse_file}")
            property 'forge.enabledGameTestNamespaces', 'rnr_concrete_flow'
            property 'mixin.env.remapRefMap', 'true'
            property 'mixin.env.refMapRemappingFile', "${project.buildDir}/createSrgToMcp/output.srg"
            mods { sneak_qa { source sourceSets.main } }
        }
    }
}
tasks.matching { it.name == 'runGameTestServer' }.configureEach { dependsOn 'createSrgToMcp' }
"""
    output.mkdir(parents=True, exist_ok=False)
    shutil.copyfile(project / "settings.gradle", output / "settings.gradle")
    shutil.copyfile(ROOT / "gradle.properties", output / "gradle.properties")
    (output / "build.gradle").write_text(
        f"plugins {{ {plugin} }}\njava.toolchain.languageVersion = JavaLanguageVersion.of({21 if neo else 17})\n"
        + run + "repositories {\n" + gradle_block(original, "repositories") + "}\ndependencies {\n"
        + "\n".join(dependencies) + "\n}\n", encoding="utf-8")

    java = output / "src/main/java" / PACKAGE
    java.mkdir(parents=True)
    shutil.copyfile(ROOT / "common/src/gameTest/java" / PACKAGE / "SneakBucketCheck.java", java / "SneakBucketCheck.java")
    shutil.copyfile(project / "src/gameTest/java" / PACKAGE / "SneakBucketTests.java", java / "SneakBucketTests.java")
    namespace = "net.neoforged" if neo else "net.minecraftforge"
    (java / "SneakStock.java").write_text(
        f'package {".".join(PACKAGE.parts)};\n@{namespace}.fml.common.Mod("sneak_qa") public class SneakStock {{}}\n',
        encoding="utf-8")
    resources = output / "src/main/resources"
    structure = resources / "data/rnr_concrete_flow" / ("structure" if neo else "structures")
    structure.mkdir(parents=True)
    shutil.copyfile(TEMPLATE, structure / "road.nbt")
    if not neo:
        shutil.copyfile(ROOT / "src/main/resources/pack.mcmeta", resources / "pack.mcmeta")
    meta = resources / "META-INF" / ("neoforge.mods.toml" if neo else "mods.toml")
    meta.parent.mkdir()
    meta.write_text('modLoader="javafml"\nloaderVersion="[4,)"\nlicense="MIT"\n'
                    '[[mods]]\nmodId="sneak_qa"\nversion="1"\ndisplayName="Sneak QA"\n', encoding="ascii")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--loader", required=True, choices=("forge", "neoforge"))
    parser.add_argument("--output", required=True, type=Path, help="New directory for the stock control")
    args = parser.parse_args()
    prepare(args.output, args.loader)
