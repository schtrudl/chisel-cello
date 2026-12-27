// See README.md for license details.

package or3

import chisel3._
import chiselcello.ChiselCello

class OR3 extends RawModule {
  val io = IO(new Bundle {
    val a = Input(Bool())
    val b = Input(Bool())
    val c = Input(Bool())
    val out = Output(Bool())
  })

  io.out := io.a | io.b | io.c
}

/** Generate SystemVerilog sources and save it in file OR3.sv
  */
object OR3 extends App {
  ChiselCello.run(
    new OR3,
    outputDir = "or3/output"
  )
}
