import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import ab_data._
import ab_parser._
import ab_blackboard._
import ab_scene._
import ab_simulators._

// https://www.scalatest.org/

class AskTellSpec extends AnyFlatSpec with Matchers {

  "ask(t) -> tell(y)" should "execute tell(y) if t is present" in {
    val parser = new AnimBachSimulParser()
    val bb = new ABBlackboard()
    val scenes = new ABSetOfScenes()
    val simul = new ABSimulExec(AB_AST_Empty_Agent(), bb, scenes)

    // tell(t) to the store
    val t = AB_SI_ATOMIC("t")
    bb.tell(t)

    // Parse agent 
    val agentStr = "ask(t) -> tell(y)"
    val agent = parser.parse_agent(agentStr)

    // Execute agent
    simul.current_agent = agent
    simul.run_one(agent)

    // Check the result
    val y = AB_SI_ATOMIC("y")
    bb.ask(y) shouldBe true
  }

  it should "not execute tell(y) if t is absent" in {
    val parser = new AnimBachSimulParser()
    val bb = new ABBlackboard()
    val scenes = new ABSetOfScenes()
    val simul = new ABSimulExec(AB_AST_Empty_Agent(), bb, scenes)

    // not tell(t) to the store

    // Parse agent
    val agentStr = "ask(t) -> tell(y)"
    val agent = parser.parse_agent(agentStr)

    // Execute agent
    simul.current_agent = agent
    simul.run_one(agent)

    // Check the result
    val y = AB_SI_ATOMIC("y")
    bb.ask(y) shouldBe false
  }

  "ask(t) & ask(r) -> tell(y)" should "execute tell(y) if t and r are present" in {
    val parser = new AnimBachSimulParser()
    val bb = new ABBlackboard()
    val scenes = new ABSetOfScenes()
    val simul = new ABSimulExec(AB_AST_Empty_Agent(), bb, scenes)

    // tell(t) and tell(r) to the store
    val t = AB_SI_ATOMIC("t")
    val r = AB_SI_ATOMIC("r")
    bb.tell(t)
    bb.tell(r)

    // Parse agent
    val agentStr = "ask(t) & ask(r) -> tell(y)"
    val agent = parser.parse_agent(agentStr)

    // Execute agent
    simul.current_agent = agent
    simul.run_one(agent)

    // Check the result
    val y = AB_SI_ATOMIC("y")
    bb.ask(y) shouldBe true
  }

  it should "not execute tell(y) if t or r is absent" in {
    val parser = new AnimBachSimulParser()
    val bb = new ABBlackboard()
    val scenes = new ABSetOfScenes()
    val simul = new ABSimulExec(AB_AST_Empty_Agent(), bb, scenes)

    // tell(t) to the store
    val t = AB_SI_ATOMIC("t")
    bb.tell(t)

    // Parse agent
    val agentStr = "ask(t) & ask(r) -> tell(y)"
    val agent = parser.parse_agent(agentStr)

    // Execute agent
    simul.current_agent = agent
    simul.run_one(agent)

    // Check the result
    val y = AB_SI_ATOMIC("y")
    bb.ask(y) shouldBe false
  }

  "nask(t) -> tell(y)" should "execute tell(y) if t is absent" in {
    val parser = new AnimBachSimulParser()
    val bb = new ABBlackboard()
    val scenes = new ABSetOfScenes()
    val simul = new ABSimulExec(AB_AST_Empty_Agent(), bb, scenes)

    // not tell(t) to the store

    // Parse agent
    val agentStr = "nask(t) -> tell(y)"
    val agent = parser.parse_agent(agentStr)

    // Execute agent
    simul.current_agent = agent
    simul.run_one(agent)

    // Check the result
    val y = AB_SI_ATOMIC("y")
    bb.ask(y) shouldBe true
  }
  
  it should "not execute tell(y) if t is present" in {
    val parser = new AnimBachSimulParser()
    val bb = new ABBlackboard()
    val scenes = new ABSetOfScenes()
    val simul = new ABSimulExec(AB_AST_Empty_Agent(), bb, scenes)

    // tell(t) to the store
    val t = AB_SI_ATOMIC("t")
    bb.tell(t)

    // Parse agent
    val agentStr = "nask(t) -> tell(y)"
    val agent = parser.parse_agent(agentStr)

    // Execute agent
    simul.current_agent = agent
    simul.run_one(agent)

    // Check the result
    val y = AB_SI_ATOMIC("y")
    bb.ask(y) shouldBe false
  }


  "parse_set_defns" should "parse set MyInteger = {zero, one, two, three, four}." in {
    val parser = new AnimBachSimulParser()
    val sets = parser.parse_set_defns("set MyInteger = {zero, one, two, three, four}.")
    sets should have size 1
    sets.head match {
      case AB_SET_DEF(name, elems) =>
        name shouldBe "MyInteger"
        elems should contain theSameElementsAs List("zero","one","two","three","four")
    }
  }

  "parse_prgm (eqn)" should "parse eqn succ(zero) = one." in {
    val parser = new AnimBachSimulParser()
    val prg = parser.parse_prgm("eqn succ(zero) = one.")
    val eqns = prg._3.asInstanceOf[List[AB_MAP_EQ]]
    eqns should have size 1
    eqns.head match {
      case AB_MAP_EQ(lhs, rhs) =>
        lhs.ab_toString shouldBe "succ(zero)"
        rhs.ab_toString shouldBe "one"
    }
  }
  
  "map declarations" should "be parsed (NOT IMPLEMENTED YET)" in {
    val parser = new AnimBachSimulParser()
    an [IllegalStateException] should be thrownBy parser.parse_prgm("map succ1: MyInt -> MyInt;")
  }

}