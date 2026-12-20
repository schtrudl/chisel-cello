// See README.md for license details.

package and

import chisel3._
import cello.Cello
// _root_ disambiguates from package chisel3.util.circt if user imports chisel3.util._
import _root_.circt.stage.ChiselStage

class AND extends Module {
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
  ChiselStage.emitSystemVerilogFile(
    new AND,
    firtoolOpts = Array(
      "-disable-all-randomization",
      "-strip-debug-info",
      "-default-layer-specialization=enable"
    )
  )
  Cello.run(
    inputNetlist = "AND.sv",
    userConstraintsFile = "files/Eco1C1G1T1.UCF.json",
    inputSensorFile = "files/Eco1C1G1T1.input.json",
    outputDeviceFile = "files/Eco1C1G1T1.output.json"
  )
}
