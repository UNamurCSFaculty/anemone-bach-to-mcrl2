package tests

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import ab_data._
import ab_parser._
import ab_blackboard._
import ab_scene._
import ab_simulators._
import tools.BachToMCRL2

// Guarded lists: [ g -> p1, ..., pn ]
// Once the guard g can be executed, g then p1 ... pn are executed in one step.
class GuardedListTest extends AnyFlatSpec with Matchers {

  private def atom(s: String) = AB_SI_ATOMIC(s)

  /** Runs one step of `agentStr` on a blackboard initially holding `initial`. */
  private def runOne(agentStr: String, initial: String*): (Boolean, ABBlackboard) = {
    val parser = new AnimBachSimulParser()
    val bb     = new ABBlackboard()
    val simul  = new ABSimulExec(AB_AST_Empty_Agent(), bb, new ABSetOfScenes())
    initial.foreach(t => bb.tell(atom(t)))
    val agent = parser.parse_agent(agentStr)
    simul.current_agent = agent
    val (ok, _) = simul.run_one(agent)
    (ok, bb)
  }

  "[ask(t) -> tell(a), tell(b)]" should "tell every primitive of the list when t is present" in {
    val (ok, bb) = runOne("[ask(t) -> tell(a), tell(b)]", "t")
    ok shouldBe true
    bb.test_ask(atom("a")) shouldBe true   // a is on the blackboard
    bb.test_ask(atom("b")) shouldBe true   // b is on the blackboard
  }

  "[get(t) -> tell(a)]" should "execute the guard once and then the list" in {
    val (ok, bb) = runOne("[get(t) -> tell(a)]", "t")
    ok shouldBe true
    bb.test_ask(atom("t")) shouldBe false   // t consumed exactly once
    bb.test_ask(atom("a")) shouldBe true    // a told
  }

  "[get(t) -> get(u)]" should "consume u, not t a second time" in {
    val (ok, bb) = runOne("[get(t) -> get(u)]", "t", "t", "u")
    ok shouldBe true
    bb.test_ask(atom("u")) shouldBe false   // u consumed by the list
    bb.test_ask(atom("t")) shouldBe true    // one copy of t left
  }

  "[ask(t) -> tell(a)]" should "block and leave the blackboard unchanged when t is absent" in {
    val (ok, bb) = runOne("[ask(t) -> tell(a)]")
    ok shouldBe false
    bb.test_ask(atom("a")) shouldBe false   // nothing told
  }

}
