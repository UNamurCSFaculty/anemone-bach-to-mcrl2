package tests

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import ab_parser._
import tools.BachToMCRL2

class BachTomCRL2Test extends AnyFlatSpec with Matchers {

  private def translate(code: String): String = {
    val parser = new AnimBachSimulParser()
    BachToMCRL2.translatePrgm(parser.parse_prgm(code))
  }

  // Bug: nask was translated to "% primitive not handled", a mCRL2
  private val naskProgram =
    """set Item = {a, b}.
      |
      |proc
      |    Lock(x: Item) = nask(busy(x)); tell(busy(x)); tell(done(x)).
      |
      |    Other(x: Item) = tell(free(x)).
      |
      |    Init = Lock(a) || Other(a).
      |""".stripMargin

  "nask" should "be translated to the nask action" in {
    val out = translate(naskProgram)
    out should include ("nask(busy(x)) . tell(busy(x)) . tell(done(x));")
  }

  it should "not produce an unhandled-primitive comment" in {
    val out = translate(naskProgram)
    out should not include ("primitive not handled")
    out should not include ("case not handled")
  }

  it should "synchronise with the blackboard's nab action" in {
    val out = translate(naskProgram)
    out should include ("nab|nask -> Nasked")
  }
}
