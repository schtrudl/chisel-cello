package chiselcello

import org.cellocad.v2.DNACompiler.runtime.Main
import org.cellocad.v2.DNACompiler.common.DNACompilerUtils
import org.cellocad.v2.DNACompiler.runtime.environment.DNACompilerRuntimeEnv
import org.cellocad.v2.common.Utils
import org.cellocad.v2.common.application.{ApplicationConfiguration, ApplicationUtils}
import org.cellocad.v2.common.exception.CelloException
import org.cellocad.v2.common.netlistConstraint.data.{NetlistConstraint, NetlistConstraintUtils}
import org.cellocad.v2.common.runtime.environment.ArgString
import org.cellocad.v2.common.stage.Stage
import org.cellocad.v2.common.target.data.{TargetData, TargetDataUtils}
import org.cellocad.v2.logicSynthesis.runtime.LSRuntimeObject
import org.cellocad.v2.placing.runtime.PLRuntimeObject
import org.cellocad.v2.results.common.Results
import org.cellocad.v2.results.netlist.Netlist
import org.cellocad.v2.technologyMapping.runtime.TMRuntimeObject
import org.cellocad.v2.export.runtime.EXRuntimeObject

import java.io.{File, IOException}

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

  def generate(
      inputNetlist: String,
      userConstraintsFile: String,
      inputSensorFile: String,
      outputDeviceFile: String,
      outputDir: String = "output",
      pythonEnv: String = "python"
  ): Unit = {
    val args = Array(
      "-inputNetlist", inputNetlist,
      "-userConstraintsFile", userConstraintsFile,
      "-inputSensorFile", inputSensorFile,
      "-outputDeviceFile", outputDeviceFile,
      "-pythonEnv", pythonEnv,
      "-outputDir", outputDir
    )
    val runEnv = new DNACompilerRuntimeEnv(args)
    runEnv.setName("DNACompiler")
    if (!runEnv.isValid) {
      throw new RuntimeException("DNACompilerRuntimeEnv is invalid!")
    }

    val logfile = Option(runEnv.getOptionValue(ArgString.LOGFILENAME)).getOrElse("log.log")
    System.setProperty(
      "logfile.name",
      runEnv.getOptionValue(ArgString.OUTPUTDIR) + Utils.getFileSeparator + logfile
    )

    val appCfg: ApplicationConfiguration =
      try {
        ApplicationUtils.getApplicationConfiguration(
          runEnv,
          ArgString.OPTIONS,
          DNACompilerUtils.getApplicationConfiguration
        )
      } catch {
        case e: IOException =>
          throw new RuntimeException("Error with application configuration file.", e)
      }
    if (!appCfg.isValid) {
      throw new RuntimeException("ApplicationConfiguration is invalid!")
    }

    val targetData: TargetData =
      TargetDataUtils.getTargetTargetData(
        runEnv,
        ArgString.USERCONSTRAINTSFILE,
        ArgString.INPUTSENSORFILE,
        ArgString.OUTPUTDEVICEFILE
      )
    if (!targetData.isValid) {
      throw new CelloException("TargetData is invalid!")
    }

    val netlistConstraint: NetlistConstraint =
      Option(
        NetlistConstraintUtils.getNetlistConstraintData(
          runEnv,
          ArgString.NETLISTCONSTRAINTFILE
        )
      ).getOrElse(new NetlistConstraint())
    val outputDirectory = new File(runEnv.getOptionValue(ArgString.OUTPUTDIR))
    val results = new Results(outputDirectory)
    val inputFilePath = runEnv.getOptionValue(ArgString.INPUTNETLIST)
    val inputFile = new File(inputFilePath)
    if (!(inputFile.exists && !inputFile.isDirectory)) {
      throw new CelloException("Input file does not exist!")
    }

    val netlist = new Netlist()
    netlist.setInputFilename(inputFilePath)

    val logicSynthesisStage: Stage = appCfg.getStageByName("logicSynthesis")
    new LSRuntimeObject(
      logicSynthesisStage,
      targetData,
      netlistConstraint,
      netlist,
      results,
      runEnv
    ).execute()

    val technologyMappingStage: Stage = appCfg.getStageByName("technologyMapping")
    new TMRuntimeObject(
      technologyMappingStage,
      targetData,
      netlistConstraint,
      netlist,
      results,
      runEnv
    ).execute()

    val placingStage: Stage = appCfg.getStageByName("placing")
    new PLRuntimeObject(
      placingStage,
      targetData,
      netlistConstraint,
      netlist,
      results,
      runEnv
    ).execute()

    val exportStage: Stage = appCfg.getStageByName("export")
    new EXRuntimeObject(
      exportStage,
      targetData,
      netlistConstraint,
      netlist,
      results,
      runEnv
    ).execute()
  }
}