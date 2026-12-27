package chiselcello

import java.io.File
import java.lang.reflect.InvocationTargetException
import java.net.URLClassLoader
import java.nio.file.{Files, Paths}

object Cello1 {
  private def absolutePath(path: String): String =
    Paths.get(path).toAbsolutePath.normalize.toString

  private def outputPath(path: String): String = {
    val absolute = absolutePath(path)
    if (absolute.endsWith(File.separator)) absolute
    else absolute + File.separator
  }

  private def run(args: Seq[String]): Unit = {
    val checkout = Paths
      .get(sys.props.getOrElse("user.dir", "."))
      .resolve("cello1")
      .toAbsolutePath
      .normalize
    if (!Files.isRegularFile(checkout.resolve("pom.xml"))) {
      throw new IllegalStateException(
        s"Cello v1 checkout not found at $checkout; run python3 bootstrap-cello1.py"
      )
    }

    val classpath = sys.props
      .getOrElse("java.class.path", "")
      .split(File.pathSeparator)
      .filter(_.nonEmpty)
      .map(path => Paths.get(path).toUri.toURL)
    val loader = new URLClassLoader(
      (checkout.toUri.toURL +: classpath),
      ClassLoader.getPlatformClassLoader
    )
    val currentThread = Thread.currentThread()
    val previousContextLoader = currentThread.getContextClassLoader
    try {
      currentThread.setContextClassLoader(loader)
      val main = loader
        .loadClass("org.cellocad.MIT.dnacompiler.CelloMain")
        .getMethod("main", classOf[Array[String]])
      try main.invoke(null, args.toArray.asInstanceOf[AnyRef])
      catch {
        case error: InvocationTargetException => throw error.getCause
      }
    } finally {
      currentThread.setContextClassLoader(previousContextLoader)
      loader.close()
    }
  }

  def main(
      inputNetlist: String,
      userConstraintsFile: String = "",
      inputPromotersFile: String = "",
      outputGenesFile: String = "",
      outputDir: String = "output",
      options: Seq[String] = Seq.empty
  ): Unit = {
    val args = Seq(
      "-verilog",
      absolutePath(inputNetlist),
      "-output_directory",
      outputPath(outputDir)
    ) ++
      Option(userConstraintsFile).filter(_.nonEmpty).toSeq.flatMap { path =>
        Seq("-UCF", absolutePath(path))
      } ++
      Option(inputPromotersFile).filter(_.nonEmpty).toSeq.flatMap { path =>
        Seq("-input_promoters", absolutePath(path))
      } ++
      Option(outputGenesFile).filter(_.nonEmpty).toSeq.flatMap { path =>
        Seq("-output_genes", absolutePath(path))
      } ++ options

    run(args)
  }

  def generate(
      inputNetlist: String,
      userConstraintsFile: String = "",
      inputPromotersFile: String = "",
      outputGenesFile: String = "",
      outputDir: String = "output/cello1",
      options: Seq[String] = Seq.empty
  ): Unit =
    main(
      inputNetlist,
      userConstraintsFile,
      inputPromotersFile,
      outputGenesFile,
      outputDir,
      options
    )

  def main(args: Array[String]): Unit = {
    if (args.isEmpty) {
      throw new IllegalArgumentException(
        "Usage: Cello1 <verilog-file> [Cello v1 options...]"
      )
    }
    main(args.head, options = args.drop(1).toSeq)
  }
}
