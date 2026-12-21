#!/usr/bin/env python3

from __future__ import annotations

import json
import os
from pathlib import Path, PurePosixPath
import platform
import shutil
import stat
import subprocess
import sys
import tarfile
import tempfile
from urllib.request import Request, urlopen
import zipfile


ROOT = Path(__file__).resolve().parent
INSTALL = Path(
    os.environ.get("IBIOSIM_HOME", ROOT / "target" / "ibiosim-linux64")
).expanduser().resolve()
RELEASE_API = "https://api.github.com/repos/MyersResearchGroup/iBioSim/releases/latest"
LINUX_ASSET = "iBioSim-linux64.zip"
VERSION_FILE = ".chisel-cello-ibiosim-release"


def request(url: str) -> Request:
    return Request(url, headers={"User-Agent": "chisel-cello-ibiosim-bootstrap"})


def latest_release() -> tuple[str, str]:
    with urlopen(request(RELEASE_API), timeout=60) as response:
        release = json.load(response)

    asset = next(
        (item for item in release["assets"] if item["name"] == LINUX_ASSET),
        None,
    )
    if asset is None:
        raise RuntimeError(f"Latest iBioSim release has no {LINUX_ASSET} asset")
    return release["tag_name"], asset["browser_download_url"]


def download(url: str, destination: Path) -> None:
    print(f"Downloading {url}...", flush=True)
    with urlopen(request(url), timeout=120) as response, destination.open("wb") as file:
        shutil.copyfileobj(response, file)


def safe_destination(root: Path, name: str) -> Path:
    relative = PurePosixPath(name)
    if relative.is_absolute() or ".." in relative.parts:
        raise RuntimeError(f"Unsafe archive path: {name}")
    destination = (root / Path(*relative.parts)).resolve()
    if destination != root and root not in destination.parents:
        raise RuntimeError(f"Archive path escapes installation directory: {name}")
    return destination


def extract_release(archive: Path, destination: Path) -> Path:
    destination.mkdir(parents=True)
    with zipfile.ZipFile(archive) as package:
        for member in package.infolist():
            path = safe_destination(destination, member.filename)
            mode = member.external_attr >> 16
            if stat.S_ISLNK(mode):
                raise RuntimeError(f"Unexpected symlink in iBioSim release: {member.filename}")
            if member.is_dir():
                path.mkdir(parents=True, exist_ok=True)
                continue
            path.parent.mkdir(parents=True, exist_ok=True)
            with package.open(member) as source, path.open("wb") as target:
                shutil.copyfileobj(source, target)
            permissions = stat.S_IMODE(mode)
            if permissions:
                path.chmod(permissions)

    candidates = [
        path.parent
        for path in destination.rglob("iBioSim.jar")
        if path.parent.name == "bin"
    ]
    if len(candidates) != 1:
        raise RuntimeError(
            f"Expected one iBioSim bin directory in {LINUX_ASSET}, found {len(candidates)}"
        )
    return candidates[0].parent


def extract_tar(archive: Path, destination: Path) -> None:
    destination.mkdir(parents=True, exist_ok=True)
    root = destination.resolve()
    with tarfile.open(archive, "r:*") as package:
        for member in package.getmembers():
            path = safe_destination(root, member.name)
            if member.isdir():
                path.mkdir(parents=True, exist_ok=True)
                continue
            if not member.isfile():
                raise RuntimeError(f"Unexpected special file in source archive: {member.name}")
            path.parent.mkdir(parents=True, exist_ok=True)
            source = package.extractfile(member)
            if source is None:
                raise RuntimeError(f"Unable to read source archive member: {member.name}")
            with source, path.open("wb") as target:
                shutil.copyfileobj(source, target)
            path.chmod(stat.S_IMODE(member.mode))


def patch_text(path: Path, old: str, new: str, expected: int = 1) -> None:
    text = path.read_text()
    count = text.count(old)
    if count == expected:
        path.write_text(text.replace(old, new))
    elif count == 0 and text.count(new) >= expected:
        return
    else:
        raise RuntimeError(
            f"Unexpected patch context in {path}: found {count} original occurrences"
        )


def patch_sources() -> None:
    dependencies = INSTALL / "dependencies"
    libsbml = dependencies / "libSBML-5.15.2-Source"
    reb2sac = dependencies / "reb2sac"

    if not libsbml.exists():
        extract_tar(
            dependencies / "libSBML-5.15.2-core-plus-packages-src.tar.gz",
            dependencies,
        )
    if not reb2sac.exists():
        extract_tar(dependencies / "reb2sac.tar.gz", dependencies)

    patch_text(
        libsbml / "src/sbml/xml/LibXMLParser.cpp",
        "xmlErrorPtr libxmlError = xmlGetLastError();",
        "const xmlError *libxmlError = xmlGetLastError();",
        expected=2,
    )
    swigdoc = libsbml / "src/bindings/swig/swigdoc.py"
    patch_text(
        swigdoc,
        "if isConst and 'unsigned int' in args >= 0:",
        "if isConst and 'unsigned int' in args:",
    )
    patch_text(
        swigdoc,
        "new_pattern = re.sub(' ', r'\\s+\\*?\\s*', pair[0])",
        "new_pattern = re.sub(' ', lambda _: r'\\s+\\*?\\s*', pair[0])",
    )
    patch_text(
        libsbml / "src/bindings/java/Makefile.in",
        """# We use a trick involving marking methods as deprecated with the Javadoc
# @deprecated comment directive, but unfortunately javac seems to pay
# attention to that and thinks we're trying to use deprecated methods.  The
# contortion below, involving the pipe and grep, filters the output from
# javac so that people don't get confused.

compile_command = "$(JAVAC)" $(JAVAC_OPTION) -d $(outdir) $(outpath)/*.java

$(outpath)/libsbml.class: libsbml_wrap.cpp $(outpath)
\t@echo $(compile_command)
\t$(shell $(compile_command) 2>&1 | grep -v deprecat)""",
        """compile_command = "$(JAVAC)" $(JAVAC_OPTION) -d $(outdir) $(outpath)/*.java

$(outpath)/libsbml.class: libsbml_wrap.cpp $(outpath)
\t@$(compile_command)""",
    )
    patch_text(
        reb2sac / "src/constraint_simulation_run_termination_decider.c",
        """        return ErrorReport( FAILING, "CreateConstraintSimulationRunTerminationDecider", 
\t\t\t    "could not create a termination time file" );""",
        """        ErrorReport( FAILING, "CreateConstraintSimulationRunTerminationDecider",
                     "could not create a termination time file" );
        END_FUNCTION("CreateConstraintSimulationRunTerminationDecider", FAILING );
        return NULL;""",
    )


BUILD_SCRIPT = """#!/usr/bin/env bash
set -euo pipefail

BUILD_DIR="$(cd -- "$(dirname -- "$0")" && pwd)"
ROOT="$(cd -- "${BUILD_DIR}/.." && pwd)"

rm -f "${ROOT}/bin/built"

for source in \\
    "libSBML-5.15.2-Source:libSBML-5.15.2-core-plus-packages-src.tar.gz" \\
    "gsl-2.4:gsl-latest.tar.gz" \\
    "GeneNet:GeneNet.tar.gz" \\
    "reb2sac:reb2sac.tar.gz"; do
    directory="${source%%:*}"
    archive="${source#*:}"
    if [ ! -d "${BUILD_DIR}/${directory}" ]; then
        tar -xf "${BUILD_DIR}/${archive}" -C "${BUILD_DIR}"
    fi
done

cd "${BUILD_DIR}/gsl-2.4"
./configure --prefix="${ROOT}" --quiet
make --quiet
make install --quiet

cd "${BUILD_DIR}/libSBML-5.15.2-Source"
./configure --prefix="${ROOT}" --with-java --enable-comp --quiet
make --quiet
make --quiet
make install --quiet

cd "${BUILD_DIR}/GeneNet"
make --quiet
cp bin/GeneNet "${ROOT}/bin/GeneNet.linux64"
cp "${ROOT}/bin/GeneNet.linux64" "${ROOT}/bin/GeneNet"

cd "${BUILD_DIR}/reb2sac"
CFLAGS="-I${ROOT}/include -O0 -g3 -DNAME_FOR_ID -std=gnu89" \\
LDFLAGS="-L${ROOT}/lib -lm" ./configure --prefix="${ROOT}/"
env WANT_AUTOCONF_2_5=1 WANT_AUTOMAKE_1_6=1 make -k -j1 install
cp "${ROOT}/bin/reb2sac" "${ROOT}/bin/reb2sac.linux64"

touch "${ROOT}/bin/built"
"""

LAUNCHER = """#!/usr/bin/env bash
set -e

BIOSIM="$(cd -- "$(dirname -- "$0")" && pwd)"
export BIOSIM

if [ ! -f "${BIOSIM}/bin/built" ] ||
   [ ! -x "${BIOSIM}/bin/GeneNet.linux64" ] ||
   [ ! -x "${BIOSIM}/bin/reb2sac.linux64" ] ||
   [ ! -e "${BIOSIM}/lib/libgsl.so" ] ||
   [ ! -e "${BIOSIM}/lib/libsbml.so" ] ||
   [ ! -e "${BIOSIM}/lib/libsbmlj.so" ]; then
    (cd "${BIOSIM}/dependencies" && bash build.sh)
fi

cd "${BIOSIM}/bin"
source ./iBioSim.linux64
"""

YOSYS_WRAPPER = """#!/bin/sh

if [ "$#" -eq 1 ] && [ -z "$1" ]; then
    yosys -V >/dev/null 2>&1 || exit $?
    exit 255
fi

exec yosys "$@"
"""


def patch_installation() -> None:
    jar = INSTALL / "bin/iBioSim.jar"
    if not jar.is_file():
        raise RuntimeError(f"iBioSim jar not found in installation: {jar}")

    dependencies = INSTALL / "dependencies"
    build_script = dependencies / "build.sh"
    launcher = INSTALL / "iBioSim"
    if not build_script.is_file() or not launcher.is_file():
        raise RuntimeError("iBioSim release is missing its dependency build script or launcher")

    patch_sources()
    build_script.write_text(BUILD_SCRIPT)
    build_script.chmod(0o755)
    launcher.write_text(LAUNCHER)
    launcher.chmod(0o755)
    (INSTALL / "bin/Yosys").write_text(YOSYS_WRAPPER)
    (INSTALL / "bin/Yosys").chmod(0o755)

    executable_files = [launcher, INSTALL / "bin/iBioSim.linux64"]
    for path in executable_files:
        if not path.is_file():
            raise RuntimeError(f"iBioSim executable not found: {path}")
        path.chmod(path.stat().st_mode | stat.S_IXUSR | stat.S_IXGRP | stat.S_IXOTH)


def native_dependencies_ready() -> bool:
    required = (
        INSTALL / "bin/built",
        INSTALL / "bin/GeneNet.linux64",
        INSTALL / "bin/reb2sac.linux64",
        INSTALL / "lib/libgsl.so",
        INSTALL / "lib/libsbml.so",
        INSTALL / "lib/libsbmlj.so",
    )
    return all(path.exists() for path in required)


def build_native_dependencies() -> None:
    if native_dependencies_ready():
        print("iBioSim native dependencies are already built.", flush=True)
        return

    required_commands = ("gcc", "make", "bison", "flex", "swig", "javac", "python3")
    missing = [command for command in required_commands if shutil.which(command) is None]
    if missing:
        raise RuntimeError(
            "Missing native build tools: " + ", ".join(missing)
        )

    print("Building iBioSim native dependencies...", flush=True)
    subprocess.run(["bash", str(INSTALL / "dependencies/build.sh")], check=True)
    if not native_dependencies_ready():
        raise RuntimeError("iBioSim native dependency build finished without required outputs")


def install_release(tag: str, url: str) -> None:
    if INSTALL.exists():
        marker = INSTALL / VERSION_FILE
        if marker.is_file():
            installed_tag = marker.read_text().strip()
            if installed_tag != tag:
                raise RuntimeError(
                    f"{INSTALL} contains iBioSim {installed_tag}, latest is {tag}; "
                    "move the existing installation before upgrading"
                )
        elif not (INSTALL / "bin/iBioSim.jar").is_file():
            raise RuntimeError(f"{INSTALL} exists but is not an iBioSim installation")
        else:
            raise RuntimeError(
                f"{INSTALL} is not managed by this bootstrap; move it before installing"
            )
        return

    INSTALL.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="ibiosim-bootstrap-", dir=INSTALL.parent) as temp:
        temporary = Path(temp)
        archive = temporary / LINUX_ASSET
        download(url, archive)
        extracted = temporary / "extracted"
        release_root = extract_release(archive, extracted)
        shutil.move(str(release_root), str(INSTALL))
    (INSTALL / VERSION_FILE).write_text(f"{tag}\n")


def main() -> None:
    if sys.platform != "linux" or platform.machine() not in ("x86_64", "amd64"):
        raise RuntimeError("The iBioSim bootstrap currently supports Linux x86_64 only")

    tag, url = latest_release()
    print(f"Using latest iBioSim release {tag}.", flush=True)
    install_release(tag, url)
    patch_installation()
    build_native_dependencies()
    print(f"Patched iBioSim {tag} installed at {INSTALL}", flush=True)


if __name__ == "__main__":
    try:
        main()
    except (OSError, RuntimeError, subprocess.CalledProcessError, zipfile.BadZipFile) as error:
        print(f"iBioSim bootstrap failed: {error}", file=sys.stderr)
        sys.exit(1)
