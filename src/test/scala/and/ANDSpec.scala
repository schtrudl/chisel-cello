// See README.md for license details.

package and

import chisel3._
import chisel3.simulator.scalatest.ChiselSim
import org.scalatest.freespec.AnyFreeSpec

/**
  * This is a trivial example of how to run this Specification
  * From within sbt use:
  * {{{
  * testOnly and.ANDSpec
  * }}}
  * From a terminal shell use:
  * {{{
  * sbt 'testOnly and.ANDSpec'
  * }}}
  * Testing from mill:
  * {{{
  * mill cccccc.test.testOnly and.ANDSpec
  * }}}
  */
class ANDSpec extends AnyFreeSpec with ChiselSim {

  "And should calculate proper bitwise and" in {
    simulate(new AND) { dut =>
      for (a <- Seq(false, true); b <- Seq(false, true)) {
        dut.io.a.poke(a.B)
        dut.io.b.poke(b.B)
        dut.io.out.expect((a && b).B)
      }
    }
  }
}
