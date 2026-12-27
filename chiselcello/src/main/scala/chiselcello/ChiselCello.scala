package chiselcello

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Paths}
import java.util.regex.Pattern

object ChiselCello {
  private val ansiModule = Pattern.compile(
    "(?s)\\bmodule\\s+([A-Za-z_$][\\w$]*)\\s*\\((.*?)\\)\\s*;"
  )

  private def cello1Verilog(systemVerilogFile: String): String = {
    val sourcePath = Paths.get(systemVerilogFile)
    val source = new String(Files.readAllBytes(sourcePath), StandardCharsets.UTF_8)
    val matcher = ansiModule.matcher(source)
    if (!matcher.find()) {
      throw new IllegalArgumentException(
        s"Cello v1 requires a simple ANSI Verilog module header in $systemVerilogFile"
      )
    }

    var direction: Option[String] = None
    val inputs = scala.collection.mutable.ArrayBuffer.empty[String]
    val outputs = scala.collection.mutable.ArrayBuffer.empty[String]
    matcher.group(2).split(",").foreach { rawPort =>
      val port = rawPort.trim
      val declaration = "(input|output)\\s+(?:wire\\s+)?([A-Za-z_$][\\w$]*)".r
      port match {
        case declaration(newDirection, firstName) =>
          direction = Some(newDirection)
          if (newDirection == "input") inputs += firstName else outputs += firstName
        case name if name.matches("[A-Za-z_$][\\w$]*") =>
          direction match {
            case Some("input") => inputs += name
            case Some("output") => outputs += name
            case _ =>
              throw new IllegalArgumentException(
                s"Cannot determine Cello v1 port direction for '$name'"
              )
          }
        case _ =>
          throw new IllegalArgumentException(
            s"Cello v1 supports only scalar input/output ports; unsupported port '$port'"
          )
      }
    }
    if (inputs.isEmpty || outputs.isEmpty) {
      throw new IllegalArgumentException("Cello v1 requires at least one input and one output")
    }

    val ports = s"output ${outputs.mkString(", ")}, input ${inputs.mkString(", ")}"
    val converted = source.substring(0, matcher.start) +
      s"module ${matcher.group(1)}($ports);" +
      source.substring(matcher.end).replaceAll("\\s*endmodule", " endmodule")
    val verilogPath = sourcePath.resolveSibling(
      sourcePath.getFileName.toString.stripSuffix(".sv") + ".v"
    )
    Files.write(verilogPath, converted.getBytes(StandardCharsets.UTF_8))
    verilogPath.toString
  }

  private def chisel(gen: => chisel3.RawModule, outputDir: String): String = {
    import _root_.circt.stage.ChiselStage
    var topName: Option[String] = None
    def makeModule: chisel3.RawModule = {
      val module = gen
      topName = Some(module.name)
      module
    }

    ChiselStage.emitSystemVerilogFile(
      makeModule,
      args = Array("--target-dir", outputDir),
      firtoolOpts = Array(
        "-disable-all-randomization",
        "-strip-debug-info",
        "-default-layer-specialization=enable"
      )
    )

    return s"$outputDir/${topName.getOrElse(
        throw new IllegalStateException("Chisel did not report the generated module name")
      )}.sv";
  }

  def run(
      gen: => chisel3.RawModule,
      outputDir: String = "output",
      userConstraintsFile: String = "files/Eco1C1G1T1.UCF.json",
      inputSensorFile: String = "files/Eco1C1G1T1.input.json",
      outputDeviceFile: String = "files/Eco1C1G1T1.output.json"
  ): Unit = {
    val verilogFile = chisel(gen, outputDir);

    Cello.generate(
      inputNetlist = verilogFile,
      userConstraintsFile = userConstraintsFile,
      inputSensorFile = inputSensorFile,
      outputDeviceFile = outputDeviceFile,
      outputDir = outputDir
    )
  }

  def run1(
      gen: => chisel3.RawModule,
      outputDir: String = "output",
      userConstraintsFile: String = "",
      inputPromotersFile: String = "",
      outputGenesFile: String = "",
      options: Seq[String] = Seq.empty
  ): Unit = {
    val systemVerilogFile = chisel(gen, outputDir)
    val verilogFile = cello1Verilog(systemVerilogFile)

    Cello1.generate(
      inputNetlist = verilogFile,
      userConstraintsFile = userConstraintsFile,
      inputPromotersFile = inputPromotersFile,
      outputGenesFile = outputGenesFile,
      outputDir = outputDir,
      options = Seq("-eugene", "false", "-plasmid", "false") ++ options
    )
  }

  def run2(
      gen: => chisel3.RawModule,
      outputDir: String = "output"
  ): Unit = {
    val verilog = chisel(gen, outputDir);

    BioSim.verilogToSBOL(verilog, outputDir)
  }
}
