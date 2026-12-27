// See README.md for license details.

package or

import chisel3._
import chisel3.simulator.scalatest.ChiselSim
import org.scalatest.freespec.AnyFreeSpec

class ORSpec extends AnyFreeSpec with ChiselSim {

  "Or should calculate proper bitwise or" in {
    simulateRaw(new OR) { dut =>
      for (a <- Seq(false, true); b <- Seq(false, true)) {
        dut.io.a.poke(a.B)
        dut.io.b.poke(b.B)
        dut.io.out.expect((a || b).B)
      }
    }
  }
}
