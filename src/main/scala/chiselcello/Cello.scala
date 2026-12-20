package chiselcello

import org.cellocad.v2.DNACompiler.runtime.Main

object Cello {
  def main(
      inputNetlist: String,
      userConstraintsFile: String,
      inputSensorFile: String,
      outputDeviceFile: String,
      outputDir: String = "output",
      pythonEnv: String = "python"
  ): Unit = {
    Main.main(Array(
      "-inputNetlist", inputNetlist,
      "-userConstraintsFile", userConstraintsFile,
      "-inputSensorFile", inputSensorFile,
      "-outputDeviceFile", outputDeviceFile,
      "-pythonEnv", pythonEnv,
      "-outputDir", outputDir
    ))
  }
}