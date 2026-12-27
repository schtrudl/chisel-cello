// See README.md for license details.

package or3

import chisel3._
import chisel3.simulator.scalatest.ChiselSim
import org.scalatest.freespec.AnyFreeSpec

class OR3Spec extends AnyFreeSpec with ChiselSim {

  "Or3 should calculate proper bitwise or" in {
    simulateRaw(new OR3) { dut =>
      for (a <- Seq(false, true); b <- Seq(false, true); c <- Seq(false, true)) {
        dut.io.a.poke(a.B)
        dut.io.b.poke(b.B)
        dut.io.c.poke(c.B)
        dut.io.out.expect((a || b || c).B)
      }
    }
  }
}
