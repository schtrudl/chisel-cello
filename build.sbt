ThisBuild / scalaVersion := "2.13.18"
ThisBuild / version := "0.1.0"
ThisBuild / organization := "com.github.schtrudl"

val chiselVersion = "7.17.0"
val scalatestVersion = "3.2.19"
val ibiosimHome = file(
  sys.env.getOrElse("IBIOSIM_HOME", "target/ibiosim-linux64")
)
val ibiosimJar = ibiosimHome / "bin" / "iBioSim.jar"
val ibiosimJarClasspathEntry = Attributed.blank(
  xsbti.HashedVirtualFileRef.of(
    ibiosimJar.getAbsolutePath,
    sbt.io.Hash.toHex(sbt.io.Hash(ibiosimJar)),
    ibiosimJar.length()
  )
)

def scalaRuntimeFirst(
    classpath: Seq[Attributed[xsbti.HashedVirtualFileRef]]
): Seq[Attributed[xsbti.HashedVirtualFileRef]] =
  classpath.sortBy { entry =>
    val name = entry.data.name
    if (name.startsWith("scala-library-") || name.startsWith("scala-reflect-")) 0 else 1
  }

lazy val sharedSettings = Seq(
  Compile / dependencyClasspath := scalaRuntimeFirst((Compile / dependencyClasspath).value),
  Runtime / dependencyClasspath := scalaRuntimeFirst((Runtime / dependencyClasspath).value),
  Compile / run / fork := true,
  Compile / run / javaOptions ++= Seq(
    "--add-opens=java.base/java.lang=ALL-UNNAMED",
    "--add-opens=java.base/java.util=ALL-UNNAMED",
    "-Dlog4j.configurationFile=chiselcello-log4j2.xml"
  ),
  Compile / run / javaOptions ++= {
    if (sys.props.get("chiselcello.debug").contains("true"))
      Seq("-Dchiselcello.consoleLevel=INFO")
    else Seq.empty
  },
  Compile / run / baseDirectory := (LocalRootProject / baseDirectory).value,
  resolvers += Resolver.mavenLocal,
  excludeDependencies ++= Seq(
    ExclusionRule("org.slf4j", "slf4j-simple"),
    ExclusionRule("org.slf4j", "slf4j-log4j12")
  ),
  dependencyOverrides += "org.mvel" % "mvel2" % "2.2.8.Final-java21",
  scalacOptions ++= Seq(
    "-language:reflectiveCalls",
    "-deprecation",
    "-feature",
    "-Xcheckinit",
    "-Ymacro-annotations"
  ),
  addCompilerPlugin(
    ("org.chipsalliance" % "chisel-plugin" % chiselVersion).cross(CrossVersion.full)
  )
)

lazy val chiselcello = (project in file("chiselcello"))
  .settings(
    sharedSettings,
    name := "chiselcello",
    Compile / unmanagedJars := (Compile / unmanagedJars).value.filterNot(
      entry => Set("cello2.jar", "mvel2-2.6.0.Final.jar").contains(entry.data.name)
    ) :+ ibiosimJarClasspathEntry,
    Runtime / unmanagedJars := (Runtime / unmanagedJars).value.filterNot(
      entry => Set("cello2.jar", "mvel2-2.6.0.Final.jar").contains(entry.data.name)
    ) :+ ibiosimJarClasspathEntry,
    libraryDependencies ++= Seq(
      "org.chipsalliance" %% "chisel" % chiselVersion,
      "org.cellocad.v2" % "cello-dnacompiler" % "2.0.1-SNAPSHOT",
    )
  )

lazy val and = (project in file("and"))
  .dependsOn(chiselcello)
  .settings(
    sharedSettings,
    name := "and",
    libraryDependencies += "org.scalatest" %% "scalatest" % scalatestVersion % "test"
  )

lazy val or = (project in file("or"))
  .dependsOn(chiselcello)
  .settings(
    sharedSettings,
    name := "or",
    libraryDependencies += "org.scalatest" %% "scalatest" % scalatestVersion % "test"
  )

lazy val or3 = (project in file("or3"))
  .dependsOn(chiselcello)
  .settings(
    sharedSettings,
    name := "or3",
    libraryDependencies += "org.scalatest" %% "scalatest" % scalatestVersion % "test"
  )

lazy val root = (project in file("."))
  .aggregate(chiselcello, and, or, or3)
  .settings(name := "chisel-cello")
