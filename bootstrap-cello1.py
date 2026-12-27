#!/usr/bin/env python3

from pathlib import Path
import subprocess
import sys


ROOT = Path(__file__).resolve().parent
CHECKOUT = ROOT / "cello1"
REVISION = "11644045e5ab677965a8e5765db2fb8535484a53"
URL = "https://github.com/CIDARLAB/cello.git"
LOMBOK_VERSION = "1.18.42"


def run(*command: str, cwd: Path | None = None) -> None:
    subprocess.run(command, cwd=cwd, check=True)


def checkout() -> Path:
    if CHECKOUT.exists():
        if not (CHECKOUT / ".git").exists():
            raise RuntimeError(f"{CHECKOUT} exists but is not a git checkout")
        current = subprocess.run(
            ["git", "-C", str(CHECKOUT), "rev-parse", "HEAD"],
            check=True,
            capture_output=True,
            text=True,
        ).stdout.strip()
        if current != REVISION:
            raise RuntimeError(
                f"{CHECKOUT} is at {current}, expected {REVISION}; "
                "move it aside before bootstrapping"
            )
        return CHECKOUT

    run("git", "clone", "--filter=blob:none", "--no-checkout", URL, str(CHECKOUT))
    run("git", "-C", str(CHECKOUT), "fetch", "--depth=1", "origin", REVISION)
    run("git", "-C", str(CHECKOUT), "checkout", "--detach", "FETCH_HEAD")
    return CHECKOUT


def replace(path: Path, old: str, new: str) -> None:
    text = path.read_text()
    if new in text:
        return
    if text.count(old) != 1:
        raise RuntimeError(f"Expected one patch location in {path}")
    path.write_text(text.replace(old, new, 1))


def patch_sources() -> None:
    pom = CHECKOUT / "pom.xml"
    replace(
        pom,
        """<artifactId>maven-compiler-plugin</artifactId>
                <version>3.7.0</version>
            </plugin>""",
        f"""<artifactId>maven-compiler-plugin</artifactId>
                <version>3.14.1</version>
                <configuration>
                    <annotationProcessorPaths>
                        <path>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                            <version>{LOMBOK_VERSION}</version>
                        </path>
                    </annotationProcessorPaths>
                </configuration>
            </plugin>""",
    )
    replace(
        pom,
        "<maven.compiler.source>1.8</maven.compiler.source>\n"
        "        <maven.compiler.target>1.8</maven.compiler.target>",
        "<maven.compiler.release>8</maven.compiler.release>",
    )
    replace(pom, "<version>1.16.6</version>", f"<version>{LOMBOK_VERSION}</version>")


def install_local_jars() -> None:
    install = (
        "mvn",
        "-q",
        "install:install-file",
    )
    run(
        *install,
        f"-Dfile={CHECKOUT / 'resources/library/NetSynth.jar'}",
        "-DgroupId=org.cellocad",
        "-DartifactId=netsynth",
        "-Dversion=1.0",
        "-Dpackaging=jar",
        cwd=CHECKOUT,
    )
    run(
        *install,
        f"-Dfile={CHECKOUT / 'resources/library/eugene-2.0.1-SNAPSHOT-jar-with-dependencies.jar'}",
        "-DgroupId=org",
        "-DartifactId=eugene",
        "-Dversion=2.0.1-SNAPSHOT",
        "-Dpackaging=jar",
        cwd=CHECKOUT,
    )


def main() -> None:
    checkout()
    patch_sources()
    install_local_jars()
    print("Building patched Cello v1...", flush=True)
    run("mvn", "-q", "-DskipTests=true", "install", cwd=CHECKOUT)
    print(f"Cello v1 is ready in {CHECKOUT}", flush=True)


if __name__ == "__main__":
    try:
        main()
    except (OSError, RuntimeError, subprocess.CalledProcessError) as error:
        print(f"Cello v1 bootstrap failed: {error}", file=sys.stderr)
        sys.exit(1)
