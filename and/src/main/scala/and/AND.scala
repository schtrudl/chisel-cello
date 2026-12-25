// See README.md for license details.

package and

import chisel3._
import chiselcello.ChiselCello

class AND extends RawModule {
  val io = IO(new Bundle {
    val a = Input(Bool())
    val b = Input(Bool())
    val out = Output(Bool())
  })

  io.out := io.a & io.b
}

/** Generate SystemVerilog sources and save it in file AND.sv
  */
object AND extends App {
  ChiselCello.run(
    new AND,
    outputDir = "and/output",
    userConstraintsFile = "files/Eco1C1G1T1.UCF.json",
    inputSensorFile = "files/Eco1C1G1T1.input.json",
    outputDeviceFile = "files/Eco1C1G1T1.output.json"
  )
}
