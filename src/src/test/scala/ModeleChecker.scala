import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import ab_data._
import ab_parser._
import ab_blackboard._
import ab_scene._
import ab_simulators._


/* 
 * Some tests on the model checker to be verify if the model checker is working correctly.
 * I have made some tests on sum and conditions (with ask), I haven't a lot of time to do more.
 * The number of tests must be significantly increased to prove that the functionality is mostly bug-free.
 */

class ModelCheckerSpec extends AnyFlatSpec with Matchers {

    "Model checker : tell(t)" should "establish Reach #t=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(t)"
        val formulaStr = "Reach #t=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)


        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }

    // logically before tell(t) we must be able to reach Reach #t=0
    "Model checker : tell(t)" should "establish Reach #t=0" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(t)"
        val formulaStr = "Reach #t=0"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, _, _) = mc.check_lts(10, agent, formula)

        result shouldBe true
    }

    "Model checker : proc MainProc = tell(a);tell(b)." should "establish Reach #a=1 & #b=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val procStr = "proc MainProc = tell(a);tell(b)."
        val procs = parser.parse_procedure(procStr)
        bb.addProcDecls(procs)

        val agentStr = "MainProc"
        val formulaStr = "Reach #a=1 & #b=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }


    "Model checker : sum id in IDs = tell(msg(id))" should "establish Reach #msg(1)=1 | #msg(2)=1 | #msg(3)=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val setStr = "set IDs = {1,2,3}."
        val sets = parser.parse_set_defns(setStr)
        bb.addDecls(sets)

        val procStr = "proc MainProc = sum id in IDs : tell(msg(id))."
        val procs = parser.parse_procedure(procStr)
        bb.addProcDecls(procs)

        val agentStr = "MainProc"
        val formulaStr = "Reach #msg(1)=1 | #msg(2)=1 | #msg(3)=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }

    "Model checker : proc MainProc = tell(a); (ask(a) -> tell(b))." should "establish Reach #a=1 & #b=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val procStr = "proc MainProc = tell(a); (ask(a) -> tell(b))."
        val procs = parser.parse_procedure(procStr)
        bb.addProcDecls(procs)

        val agentStr = "MainProc"
        val formulaStr = "Reach #a=1 & #b=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }


    "Model checker : (tell(a) + tell(b))" should "establish Reach #a=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a) + tell(b)"
        val formulaStr = "Reach #a=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }

    "Model checker : (tell(a) + tell(b))" should "establish Reach #b=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a) + tell(b)"
        val formulaStr = "Reach #b=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }


    "Model checker : tell(a); tell(b)" should "establish Next Reach #a=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a); tell(b)"
        val formulaStr = "Next Reach #a=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }

    "Model checker : tell(a); tell(b); get(a)" should "establish Next (#a=1) Until (#b=1)" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a); tell(b); get(a)"
        val formulaStr = "Next (#a=1) Until (#b=1)"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }

    "Model checker : tell(a); tell(a); tell(a)" should "establish Reach #a>2" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a); tell(a); tell(a)"
        val formulaStr = "Reach #a>2"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)

        println("Result: " + result)
        println("Trace:")
        lprim.foreach(x => println(x.ab_toString))

        result shouldBe true
    }

    
    "Model checker : tell(a);tell(b) + tell(c);tell(d)" should "establish Reach #a=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a);tell(b) + tell(c);tell(d)"
        val formulaStr = "Reach #a=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)
        result shouldBe true
    }

    "Model checker : tell(a);tell(b) + tell(c);tell(d)" should "establish Reach #b=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a);tell(b) + tell(c);tell(d)"
        val formulaStr = "Reach #b=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)
        result shouldBe true
    }

    "Model checker : tell(a);tell(b) + tell(c);tell(d)" should "establish Reach #c=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a);tell(b) + tell(c);tell(d)"
        val formulaStr = "Reach #c=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)
        result shouldBe true
    }

    "Model checker : tell(a);tell(b) + tell(c);tell(d)" should "establish Reach #d=1" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a);tell(b) + tell(c);tell(d)"
        val formulaStr = "Reach #d=1"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)
        result shouldBe true
    }

    "Model checker : tell(a);tell(b) + tell(c);tell(d)" should "not establish Reach (#b=1 & #a=0)" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a);tell(b) + tell(c);tell(d)"
        val formulaStr = "Reach (#b=1 & #a=0)"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)
        result shouldBe false
    }

    "Model checker : tell(a);tell(b) + tell(c);tell(d)" should "not establish Reach (#d=1 & #c=0)" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a);tell(b) + tell(c);tell(d)"
        val formulaStr = "Reach (#d=1 & #c=0)"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)
        result shouldBe false
    }

    "Model checker : tell(a);tell(b) + tell(c);tell(d)" should "not establish Reach (#c=1 & #a=1)" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a);tell(b) + tell(c);tell(d)"
        val formulaStr = "Reach (#c=1 & #a=1)"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)
        result shouldBe false
    }

    "Model checker : tell(a) + tell(b);tell(c)" should "establish Reach (#c=1)" in {
        val parser = new AnimBachSimulParser()
        val bb = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc = new ABSimulCheckLTS(bb, scenes)

        val agentStr = "tell(a) + tell(b);tell(c)"
        val formulaStr = "Reach (#c=1)"

        val agent = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)

        val (result, path, lprim) = mc.check_lts(10, agent, formula)
        result shouldBe true
    }





}

