package chiselcello

import edu.utah.ece.async.ibiosim.synthesis.VerilogCompiler.VerilogParser
import edu.utah.ece.async.ibiosim.synthesis.VerilogCompiler.VerilogConstructs.VerilogModule
import edu.utah.ece.async.ibiosim.synthesis.VerilogCompiler.VerilogToSBOL
import edu.utah.ece.async.ibiosim.synthesis.VerilogCompiler.VerilogToSBML
import org.sbml.jsbml.SBMLWriter
import org.sbolstandard.core2.SBOLWriter

import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters._

object BioSim {
  def verilogToSBOL(
      verilog: String,
      outputDir: String,
      flat: Boolean = false
  ): Seq[Path] = {
    val modules = parseModules(Seq(Path.of(verilog)))
    val output = prepareOutputDirectory(Path.of(outputDir))
    val converter = new VerilogToSBOL(flat)

    modules.map { module =>
      val document = converter.convertVerilog2SBOL(module).getSBOLDocument
      val outputFile = output.resolve(s"${module.getModuleId}.xml")
      SBOLWriter.write(document, outputFile.toString)
      verifyOutput(outputFile, "SBOL")
      outputFile
    }.distinct
  }

  def verilogToSBML(verilog: String, outputDir: String): Seq[Path] = {
    val modules = parseModules(Seq(Path.of(verilog)))
    val modulesById =
      modules.map(module => module.getModuleId -> module).toMap.asJava
    val output = prepareOutputDirectory(Path.of(outputDir))

    modules.map { module =>
      val document =
        new VerilogToSBML(modulesById)
          .convertVerilogToSBML(module)
          .getSBMLDocument
      val outputFile = output.resolve(s"${module.getModuleId}.xml")
      SBMLWriter.write(document, outputFile.toFile, ' ', 2.toShort)
      verifyOutput(outputFile, "SBML")
      outputFile
    }.distinct
  }

  private def parseModules(verilogFiles: Seq[Path]): Seq[VerilogModule] = {
    require(verilogFiles.nonEmpty, "At least one Verilog file must be provided")

    val inputs = verilogFiles.map(_.toAbsolutePath.normalize())
    inputs.foreach { input =>
      require(
        Files.isRegularFile(input),
        s"Verilog file does not exist: $input"
      )
    }

    val parser = new VerilogParser()
    inputs.map(input => parser.parseVerilogFile(input.toFile))
  }

  private def prepareOutputDirectory(outputDir: Path): Path = {
    val output = outputDir.toAbsolutePath.normalize()
    Files.createDirectories(output)
    output
  }

  private def verifyOutput(outputFile: Path, format: String): Unit = {
    if (!Files.isRegularFile(outputFile)) {
      throw new IllegalStateException(
        s"iBioSim did not produce $format XML: $outputFile"
      )
    }
  }
}
