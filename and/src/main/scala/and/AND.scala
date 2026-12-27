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
  ChiselCello.run1(
    new AND,
    outputDir = "and/output"
  )
}
