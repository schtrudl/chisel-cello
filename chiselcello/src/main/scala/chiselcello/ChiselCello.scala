package chiselcello

object ChiselCello {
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
      userConstraintsFile: String = "files/Eco1C1G1T1.UCF.json",
      inputSensorFile: String = "files/Eco1C1G1T1.input.json",
      outputDeviceFile: String = "files/Eco1C1G1T1.output.json"
  ): Unit = {
    val verilogFile = chisel(gen, outputDir);

    Cello1.generate(
      inputNetlist = verilogFile,
      userConstraintsFile = userConstraintsFile,
      inputPromotersFile = inputSensorFile,
      outputGenesFile = outputDeviceFile,
      outputDir = outputDir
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
