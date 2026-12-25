#!/usr/bin/env python3

from pathlib import Path
import subprocess
import sys


ROOT = Path(__file__).resolve().parent
BUILD = ROOT / "target" / "cello-build"
MAVEN_FLAGS = [
    "-q",
    "-DskipTests",
    "-Dmaven.javadoc.skip=true",
    "-Dgpg.skip=true",
    "install",
]

SOURCES = {
    "mvel": (
        "https://github.com/mvel/mvel.git",
        "e2b654cbcc3a2012131c0e1d9289ac2feaa964e9",
    ),
    "sbol-data": (
        "https://github.com/SynBioDex/sbol-data.git",
        "5b7ebfb6a4dcd9838f451547c25fc0a0c72ae41d",
    ),
    "libsbolj": (
        "https://github.com/SynBioDex/libSBOLj.git",
        "92aa1a5d562231f71f8a66901cca520f4fb57d31",
    ),
    "virtualparts": (
        "https://github.com/ICO2S/vpr-data.git",
        "38fd17432bd6818b5def069a70f07da11ea75857",
    ),
    "biojava": (
        "https://github.com/biojava/biojava.git",
        "7a86a398a8a8c743bcb6a1062c6cb3b25f897177",
    ),
    "eugene": (
        "https://github.com/CIDARLAB/eugene-v2.0.git",
        "510356c5e3d6cd987ebe91f7b87d3be7b344ca47",
    ),
    "cello": (
        "https://github.com/CIDARLAB/Cello-v2.git",
        "1b93575b8aa7e40e132381e3a9b29b1aa7f7a8e4",
    ),
}


def run(*command: str, cwd: Path | None = None) -> None:
    subprocess.run(command, cwd=cwd, check=True)


def clone(name: str) -> Path:
    url, revision = SOURCES[name]
    path = BUILD / name
    if path.exists():
        if not (path / ".git").exists():
            raise RuntimeError(f"{path} exists but is not a git checkout")
        current = subprocess.run(
            ["git", "-C", str(path), "rev-parse", "HEAD"],
            check=True,
            capture_output=True,
            text=True,
        ).stdout.strip()
        if current != revision:
            raise RuntimeError(
                f"{path} is at {current}, expected {revision}; "
                "move it aside before bootstrapping"
            )
        return path

    path.parent.mkdir(parents=True, exist_ok=True)
    run("git", "clone", "--filter=blob:none", "--no-checkout", url, str(path))
    run("git", "-C", str(path), "fetch", "--depth=1", "origin", revision)
    run("git", "-C", str(path), "checkout", "--detach", "FETCH_HEAD")
    return path


def replace(path: Path, old: str, new: str) -> None:
    text = path.read_text()
    if new and new in text:
        return
    if old in text:
        if text.count(old) != 1:
            raise RuntimeError(f"Expected one patch location in {path}")
        path.write_text(text.replace(old, new, 1))
    elif new:
        raise RuntimeError(f"Could not find patch location in {path}")


def maven(path: Path, pom: Path | None = None, extra: tuple[str, ...] = ()) -> None:
    command = ["mvn"]
    if pom is not None:
        command.extend(["-f", str(pom)])
    command.extend(extra)
    command.extend(MAVEN_FLAGS)
    run(*command, cwd=path)


def patch_sources() -> None:
    mvel = BUILD / "mvel"
    replace(
        mvel / "pom.xml",
        "<version>2.2.8.Final</version>",
        "<version>2.2.8.Final-java21</version>",
    )
    replace(
        mvel / "pom.xml",
        """<version>2.3.2</version>
                <configuration>
                    <source>1.5</source>
                    <target>1.5</target>""",
        """<version>3.13.0</version>
                <configuration>
                    <source>8</source>
                    <target>8</target>""",
    )
    replace(
        mvel / "src/main/java/org/mvel2/compiler/AbstractParser.java",
        '      CLASS_LITERALS.put("Compiler", Compiler.class);\n',
        "",
    )

    sbol_data_pom = BUILD / "sbol-data/pom.xml"
    replace(
        sbol_data_pom,
        """<artifactId>maven-compiler-plugin</artifactId>
\t\t\t\t<configuration>
\t\t\t\t\t<source>1.7</source>
\t\t\t\t\t<target>1.7</target>""",
        """<artifactId>maven-compiler-plugin</artifactId>
\t\t\t\t<version>3.13.0</version>
\t\t\t\t<configuration>
\t\t\t\t\t<release>8</release>""",
    )

    sbol_pom = BUILD / "libsbolj/pom.xml"
    replace(
        sbol_pom,
        """<version>3.1</version>
                    <configuration>
                        <source>1.8</source>
                        <target>1.8</target>""",
        """<version>3.13.0</version>
                    <configuration>
                        <release>8</release>""",
    )

    vpr_pom = BUILD / "virtualparts/pom.xml"
    replace(
        vpr_pom,
        """<source>1.7</source>
\t\t\t\t\t\t<target>1.7</target>""",
        """<release>8</release>""",
    )
    for relative in ("virtualparts.data/pom.xml", "virtualparts.sbol/pom.xml"):
        replace(
            BUILD / "virtualparts" / relative,
            "<version>2.3.2-SNAPSHOT</version>",
            "<version>2.4.1-SNAPSHOT</version>",
        )
    replace(
        BUILD / "virtualparts/virtualparts.sbol/pom.xml",
        """<version>2.3.2</version>
\t\t\t\t<configuration>
\t\t\t\t\t<source>1.7</source>
\t\t\t\t\t<target>1.7</target>
\t\t\t\t\t<encoding>${project.build.sourceEncoding}</encoding>
\t\t\t\t\t<executable>${env.JAVA_7_HOME}</executable>""",
        """<version>3.13.0</version>
\t\t\t\t<configuration>
\t\t\t\t\t<release>8</release>
\t\t\t\t\t<encoding>${project.build.sourceEncoding}</encoding>""",
    )

    replace(
        BUILD / "biojava/biojava3-core/pom.xml",
        """<artifactId>maven-compiler-plugin</artifactId>
\t\t\t\t<configuration>
\t\t\t\t\t<source>1.6</source>
\t\t\t\t\t<target>1.6</target>""",
        """<artifactId>maven-compiler-plugin</artifactId>
\t\t\t\t<version>3.13.0</version>
\t\t\t\t<configuration>
\t\t\t\t\t<release>8</release>""",
    )

    eugene_pom = BUILD / "eugene/pom.xml"
    replace(eugene_pom, "<version>2.0.0-SNAPSHOT</version>", "<version>2.0.3-SNAPSHOT</version>")
    replace(
        eugene_pom,
        "<artifactId>maven-compiler-plugin</artifactId>\n\t        \t<version>3.1</version>",
        "<artifactId>maven-compiler-plugin</artifactId>\n\t        \t<version>3.13.0</version>",
    )
    replace(eugene_pom, "<source>1.7</source>", "<release>8</release>")
    replace(eugene_pom, "<target>1.7</target>", "")
    replace(
        eugene_pom,
        "<url>http://www.biojava.org/download/maven/</url>",
        "<url>https://www.biojava.org/download/maven/</url>",
    )
    local_repository = f"""<repository>
\t\t\t<id>cello-local</id>
\t\t\t<url>file://{BUILD / 'cello/cello/cello-placing/lib'}</url>
\t\t</repository>"""
    previous_local_repository = f"""<repository>
\t\t\t<id>cello-local</id>
\t\t\t<url>file://{BUILD / 'cello/cello-placing/lib'}</url>
\t\t</repository>"""
    if previous_local_repository in eugene_pom.read_text():
        replace(eugene_pom, previous_local_repository, local_repository)
    elif local_repository not in eugene_pom.read_text():
        replace(
            eugene_pom,
            "</repositories>",
            f"{local_repository}\n\t</repositories>",
        )
    for dependency in ("drools-core", "drools-templates", "knowledge-api"):
        replace(
            eugene_pom,
            f"<artifactId>{dependency}</artifactId>\n\t\t\t<version>5.6.0.Final</version>",
            f"<artifactId>{dependency}</artifactId>\n\t\t\t<version>6.5.0.Final</version>",
        )
    replace(
        eugene_pom,
        """<groupId>org.sbolstandard</groupId>
            <artifactId>libSBOLj</artifactId>
            <version>0.7.0-SNAPSHOT</version>""",
        """<groupId>org.sbolstandard</groupId>
            <artifactId>libSBOLj-deprecated</artifactId>
            <version>1.0.0</version>""",
    )
    replace(
        eugene_pom,
        """<artifactId>jacop</artifactId>
\t\t\t<version>4.1.0</version>""",
        """<artifactId>jacop</artifactId>
\t\t\t<version>4.1.0</version>
\t\t\t<exclusions>
\t\t\t\t<exclusion>
\t\t\t\t\t<groupId>org.scala-lang</groupId>
\t\t\t\t\t<artifactId>scala-library</artifactId>
\t\t\t\t</exclusion>
\t\t\t\t<exclusion>
\t\t\t\t\t<groupId>org.scala-lang</groupId>
\t\t\t\t\t<artifactId>scala-compiler</artifactId>
\t\t\t\t</exclusion>
\t\t\t</exclusions>""",
    )
    replace(
        eugene_pom,
        "<!-- DROOLS dependencies -->",
        """<!-- DROOLS dependencies -->
\t\t<dependency>
\t\t\t<groupId>org.mvel</groupId>
\t\t\t<artifactId>mvel2</artifactId>
\t\t\t<version>2.2.8.Final-java21</version>
\t\t</dependency>""",
    )

    cello_pom = BUILD / "cello/cello/pom.xml"
    replace(
        cello_pom,
        "<maven.compiler.source>1.8</maven.compiler.source>\n    <maven.compiler.target>1.8</maven.compiler.target>",
        "<maven.compiler.release>8</maven.compiler.release>",
    )
    replace(
        BUILD / "cello/cello/cello-export/pom.xml",
        "<version>2.0.13-SNAPSHOT</version>",
        "<version>2.0.16-SNAPSHOT</version>",
    )
    replace(
        BUILD / "cello/cello/cello-technologymapping/pom.xml",
        "<dependencies>",
        """<dependencies>
    <dependency>
      <groupId>org.apache.commons</groupId>
      <artifactId>commons-lang3</artifactId>
      <version>3.20.0</version>
    </dependency>""",
    )


def main() -> None:
    for name in SOURCES:
        print(f"Preparing {name} source...", flush=True)
        clone(name)

    patch_sources()

    print("Installing patched MVEL...", flush=True)
    maven(BUILD / "mvel")
    print("Installing Cello dependency sources...", flush=True)
    maven(BUILD / "sbol-data")
    maven(BUILD / "libsbolj")
    maven(BUILD / "virtualparts")
    maven(
        BUILD / "biojava",
        BUILD / "biojava/pom.xml",
        ("-pl", "biojava3-core", "-am"),
    )
    maven(BUILD / "eugene")
    print("Installing Cello...", flush=True)
    maven(
        BUILD / "cello",
        BUILD / "cello/cello/pom.xml",
        ("-Dmaven.compiler.proc=none",),
    )
    print("Cello runtime installed in the local Maven repository.", flush=True)


if __name__ == "__main__":
    try:
        main()
    except (OSError, RuntimeError, subprocess.CalledProcessError) as error:
        print(f"Cello bootstrap failed: {error}", file=sys.stderr)
        sys.exit(1)
