package chiselcello

object ChiselCello {
    def run(
        gen: => chisel3.Module,
        outputDir: String = "output",
        userConstraintsFile: String = "files/Eco1C1G1T1.UCF.json",
        inputSensorFile: String = "files/Eco1C1G1T1.input.json",
        outputDeviceFile: String = "files/Eco1C1G1T1.output.json"
    ): Unit = {
        import _root_.circt.stage.ChiselStage
        var topName: Option[String] = None
        def makeModule: chisel3.Module = {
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
        Cello.generate(
            inputNetlist = s"$outputDir/${topName.getOrElse(
                throw new IllegalStateException("Chisel did not report the generated module name")
            )}.sv",
            userConstraintsFile = userConstraintsFile,
            inputSensorFile = inputSensorFile,
            outputDeviceFile = outputDeviceFile,
            outputDir = outputDir
        )
    }
}