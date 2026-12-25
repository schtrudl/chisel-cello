// See README.md for license details.

package or

import chisel3._
import chiselcello.ChiselCello

class OR extends RawModule {
  val io = IO(new Bundle {
    val a = Input(Bool())
    val b = Input(Bool())
    val out = Output(Bool())
  })

  io.out := io.a | io.b
}

/** Generate SystemVerilog sources and save it in file OR.sv
  */
object OR extends App {
  ChiselCello.run(
    new OR,
    outputDir = "or/output",
    userConstraintsFile = "files/Eco1C1G1T1.UCF.json",
    inputSensorFile = "files/Eco1C1G1T1.input.json",
    outputDeviceFile = "files/Eco1C1G1T1.output.json"
  )
}
