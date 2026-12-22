import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
import scala.util.Try
import ab_data._
import ab_parser._
import ab_blackboard._
import ab_scene._
import ab_simulators._

/*
 * Model checker tests
 *
 * Expected semantics:
 *      Next φ          = EX φ          : an immediate successor satisfies φ; false if there is no successor (strong next)
 *      φ1 Until φ2     = E(φ1 U φ2)    : φ1 holds until φ2 holds; φ2 must eventually happen (strong)
 *      Reach φ         = EF φ          : a path of length >= 0 leads to φ; = true Until φ
 */
class ModelCheckerSpec extends AnyFlatSpec with Matchers {

    // Full three-way verdict: Proven / Refuted / Unknown (depth ran out before the
    // search could conclude either way -- see the "Depth" section below).
    private def checkVerdict(agentStr: String,
                       formulaStr: String,
                       depth: Int = 30,
                       sets: String = "",
                       procs: String = ""
                       ): MCVerdict = {
        val parser = new AnimBachSimulParser()
        val bb     = new ABBlackboard()
        val scenes = new ABSetOfScenes()
        val mc     = new ABSimulCheckLTS(bb, scenes)

        if (sets.nonEmpty) {
            bb.addDecls(parser.parse_set_defns(sets))
        }

        if (procs.nonEmpty) {
            bb.addProcDecls(parser.parse_procedure(procs))
        }

        val agent   = parser.parse_agent(agentStr)
        val formula = parser.parse_formula(formulaStr)
        val (result, _, lprim) = mc.check_lts(depth, agent, formula)

        println(s"[$agentStr] |= $formulaStr   (depth $depth)  -->  $result")
        lprim.foreach(x => println("    " + x.ab_toString))
        result
    }

    // Convenience wrapper for the common case: only "Proven" counts as true, both
    // "Refuted" and "Unknown" count as false. Use checkVerdict directly when a test
    // needs to distinguish a genuine refutation from an inconclusive bounded search.
    private def check(agentStr: String,
                       formulaStr: String,
                       depth: Int = 30,
                       sets: String = "",
                       procs: String = ""
                       ): Boolean =
        checkVerdict(agentStr, formulaStr, depth, sets, procs) == Proven

    //Indicates whether the parser accepts a formula. We assume that it works, that "parse_formula" throws an exception in case of failure.
    private def parses(formulaStr: String): Boolean =
        Try(new AnimBachSimulParser().parse_formula(formulaStr)).isSuccess

    /**********************************************************************/

    behavior of "Propositional formula"

    it should "to be evaluated on the initial empty store: #a=0 true" in {
        check("tell(a)", "#a=0") shouldBe true
    }

    it should "don't look to the future: #a=1 false at the start" in {
        check("tell(a)", "#a=1") shouldBe false
    }

    it should "supports & and |" in {
        check("tell(a)", "#a=0 & #b=0") shouldBe true
        check("tell(a)", "#a=1 | #b=0") shouldBe true
        check("tell(a)", "#a=1 & #b=0") shouldBe false
    }

    /**********************************************************************/

    behavior of "Next" // takes a step


    it should "look at the next step: tell(a) |= Next #a=1" in {
        check("tell(a)", "Next #a=1") shouldBe true
    }

    it should "ignoring the current state: `tell(a) |= Next #a=0` is false." in {
        check("tell(a)", "Next #a=0") shouldBe false
    }

    it should "looking at exactly one step: tell(a);tell(b) |= Next #b=1 is false" in {
        check("tell(a);tell(b)", "Next #b=1") shouldBe false
    }

    it should "counting blackboard operators as steps: nask(a);tell(b) |= Next #b=1 is false" in {
        check("nask(a);tell(b)", "Next #b=1") shouldBe false
        check("nask(a);tell(b)", "Next #b=0") shouldBe true
    }

    // Existential or universal?

    it should "existential test: tell(a)+tell(b) |= Next #a=1 and Next #b=1" in {
        // Both are true ⇒ EX (existential next). In AX (universal next), both would be false.
        check("tell(a) + tell(b)", "Next #a=1") shouldBe true
        check("tell(a) + tell(b)", "Next #b=1") shouldBe true
    }

    it should "do not mix branches: tell(a)+tell(b) |= Next (#a=1 & #b=1) is false" in {
        check("tell(a) + tell(b)", "Next (#a=1 & #b=1)") shouldBe false
    }

    it should "existential test related to parallelism: tell(a)||tell(b) |= Next #b=1" in {
        // True => the ordering is existentially chosen.
        check("tell(a) || tell(b)", "Next #b=1") shouldBe true
    }

    // Strong or weak

    it should "strong next : agent blocked get(a) |= Next #a=0 is false" in {
        // No successor.
        // Next strong =>false.
        // Next weak ⇒ true.
        check("get(a)", "Next #a=0") shouldBe false
    }

    it should "strong next : Next true is false on a blocked agent (deadlock detection)" in {
        check("ask(z)", "Next true") shouldBe false
        check("tell(z)", "Next true") shouldBe true
    }

    // Combinaison of nexts

       it should "combinaison of next : tell(a);tell(b);tell(c) |= Next Next #c=1" in {
        check("tell(a);tell(b);tell(c)", "Next Next #c=1") shouldBe true
    }

    /**********************************************************************/


    behavior of "Until"

    // test based on the present

    it should "include the present: φ2 being true initially is sufficient, φ1 being ignored" in {
        // φ1 (#a=5) is false everywhere, but φ2 (#a=0) is true in state 0/ time=0.
        check("tell(a)", "(#a=5) Until (#a=0)") shouldBe true
    }

    it should "require φ1 initially if φ2 is not true" in {
        check("tell(a);tell(b)", "(#a=1) Until (#b=1)") shouldBe false
    }

    it should "require φ1 in intermediate states" in {
        // s0: a=0,b=0 ; s1: a=1,b=0 (φ1 violated) ; s2: b=1
        check("tell(a);tell(b)", "(#a=0) Until (#b=1)") shouldBe false
    }

    it should "not requiring φ1 in the state where φ2 becomes true" in {
        check("tell(b)", "(#b=0) Until (#b=1)") shouldBe true
    }

    it should "recursion: a test over several steps (3)" in {
        check("tell(a);tell(b);tell(c)", "(#c=0) Until (#c=1)") shouldBe true
    }

    // strong or weak?

    it should "strong or weak until?: φ1 is always true but φ2 is never reached => false" in {
        // Until strong => false. Weak until => true.
        check("tell(a)", "(#b=0) Until (#b=1)") shouldBe false
    }

    it should "strong or weak until?: blocking before φ2 => false" in {
        check("get(z)", "(#a=0) Until (#a=1)") shouldBe false
        check("tell(a);get(z);tell(b)", "(#b=0) Until (#b=1)") shouldBe false
    }

    // existential or universal?

    it should "to be false on the left branch only" in {
        check("tell(a);tell(i);tell(c)", "(#c=0) Until (#b=1)") shouldBe false
    }

    it should "true if only one branch satisfies him" in {
        // Left branch: false (previous test). Right branch: true.
        // True result => E(φ1 U φ2). In A(φ1 U φ2), it would be false.
        check("tell(a);tell(i);tell(c) + tell(b);tell(c)", "(#c=0) Until (#b=1)") shouldBe true
    }

    it should "existential test related to parallelism: favorable ordering chosen" in {
        // By executing tell(b) first, a=0 holds until b=1. Universally, false.
        check("tell(a) || tell(b)", "(#a=0) Until (#b=1)") shouldBe true
    }

    it should "be false if no branch satisfies it" in {
        check("tell(a);tell(b) + tell(a);tell(c)", "(#a=0) Until (#b=1)") shouldBe false
    }

    // UNTIL + Next

    // test on the right of until
    it should "accept a temporal formula on the right: (#b=0) Until Next #b=1" in {
        // s0: Next b=1 false (s1 has b=0), φ1 true; s1: Next b=1 true (s2).
        check("tell(a);tell(b)", "(#b=0) Until (Next #b=1)") shouldBe true
    }



    /**********************************************************************/

    behavior of "Reach"

    // present and future

    it should "include the present: tell(t) |= Reach #t=0" in {
        check("tell(t)", "Reach #t=0") shouldBe true
    }

    it should "reach a future state: tell(t) |= Reach #t=1" in {
        check("tell(t)", "Reach #t=1") shouldBe true
    }

    it should "handle multiplicities: tell(a)^3 |= Reach #a>2" in {
        check("tell(a); tell(a); tell(a)", "Reach #a>2") shouldBe true
    }

    it should "handle sequences within a procedure" in {
        check("MainProc", "Reach #a=1 & #b=1",
              procs = "proc MainProc = tell(a);tell(b).") shouldBe true
    }

    it should "handle conditions" in {
        check("MainProc", "Reach #a=1 & #b=1",
              procs = "proc MainProc = tell(a); (ask(a) -> tell(b)).") shouldBe true
    }

    it should "handle sum" in {
        check("MainProc", "Reach #msg(1)=1 | #msg(2)=1 | #msg(3)=1",
              sets  = "set IDs = {1,2,3}.",
              procs = "proc MainProc = sum id in IDs : tell(msg(id)).") shouldBe true
    }

    // existential

    it should "DISCRIMINANT existential: tell(a)+tell(b) reaches a AND b (separately)" in {
        // Both true ⇒ EF. In AF, both would be false.
        check("tell(a) + tell(b)", "Reach #a=1") shouldBe true
        check("tell(a) + tell(b)", "Reach #b=1") shouldBe true
    }

    it should "reach all branches of a sequential choice" in {
        val ag = "tell(a);tell(b) + tell(c);tell(d)"
        check(ag, "Reach #a=1") shouldBe true
        check(ag, "Reach #b=1") shouldBe true
        check(ag, "Reach #c=1") shouldBe true
        check(ag, "Reach #d=1") shouldBe true
    }

    it should "respect the precedence of ; over +" in {
        check("tell(a) + tell(b);tell(c)", "Reach (#c=1)") shouldBe true
    }

    it should "not reach impossible combinations" in {
        val ag = "tell(a);tell(b) + tell(c);tell(d)"
        check(ag, "Reach (#b=1 & #a=0)") shouldBe false
        check(ag, "Reach (#d=1 & #c=0)") shouldBe false
        check(ag, "Reach (#c=1 & #a=1)") shouldBe false
        check("tell(a) + tell(b)", "Reach (#a=1 & #b=1)") shouldBe false
    }

    // deadlocks

    it should "not go past a deadlock" in {
        check("tell(a);get(b);tell(c)", "Reach #c=1") shouldBe false
    }

    it should "unblock via a parallel agent" in {
        check("tell(b) || (get(b);tell(c))", "Reach #c=1") shouldBe true
    }

    // Reach φ ≡ true Until φ

    it should "coincide with true Until φ" in {
        val cases = Seq(
            ("tell(t)",                             "#t=1"),
            ("tell(t)",                             "#t=0"),
            ("tell(a) + tell(b)",                   "#b=1"),
            ("tell(a);tell(b) + tell(c);tell(d)",   "(#c=1 & #a=1)"),
            ("tell(a);get(b);tell(c)",              "#c=1"),
            ("tell(b) || (get(b);tell(c))",         "#c=1")
        )
        for ((ag, phi) <- cases)
            withClue(s"agent=$ag, φ=$phi : ") {
                check(ag, s"Reach $phi") shouldBe check(ag, s"(true) Until ($phi)")
            }
    }



    /**********************************************************************/

    behavior of "Composition"

    it should "Next Reach: tell(a);tell(b) |= Next Reach #a=1" in {
        check("tell(a); tell(b)", "Next Reach #a=1") shouldBe true
    }

    it should "Next Reach: shift by one step (Reach includes the successor's present)" in {
        // In s0, Reach #a=0 is true, but after tell(a), a never becomes 0 again.
        check("tell(a);tell(b)", "Next Reach #a=0") shouldBe false
        check("tell(a);get(a)",  "Next Reach #a=0") shouldBe true
    }

    it should "Next Until: tell(a);tell(b);get(a) |= Next (#a=1) Until (#b=1)" in {
        // Note: both possible parenthesizations give true here; this test
        // therefore doesn't say how the parser associates Next and Until.
        check("tell(a); tell(b); get(a)", "Next (#a=1) Until (#b=1)") shouldBe true
    }

    it should "DISCRIMINANT parenthesization: tell(b) |= Next (#a=1) Until (#b=1)" in {
        // Reading Next((#a=1) Until (#b=1)) (matching the PF Until TF grammar):
        //   s1 has b=1 ⇒ true.
        // Reading (Next #a=1) Until (#b=1):
        //   s0: b=0 and Next #a=1 false ⇒ false.
        // True ⇒ Next applies to the whole Until.
        check("tell(b)", "Next (#a=1) Until (#b=1)") shouldBe true
    }


    /**********************************************************************/

    behavior of "Formula parser"

    it should "document the accepted constructs" in {
        val probes = Seq(
            "Next Next #a=1",               // nested Next (forbidden per Reuther & Jacquet)
            "Reach Next #a=1",              // Reach of a temporal formula
            "Reach (#a=0) Until (#b=1)",    // Reach and Until combined (forbidden per Reuther & Jacquet)
            "(Next #a=1) Until (#b=1)",     // temporal formula on the left of Until (outside the grammar)
            "!(#a=1)",                      // propositional negation
            "! Reach #a=1",                 // negation of a temporal formula
            "true",
            "false",
            "#a!=1",
            "#a<=1"
        )
        for (f <- probes) info(f"$f%-30s accepted = ${parses(f)}")
    }

    /**********************************************************************/

    behavior of "Depth"

    it should "reach: proven within budget, unknown when the budget runs out first" in {
        checkVerdict("tell(a);tell(b);tell(c)", "Reach #c=1", depth = 3) shouldBe Proven
        checkVerdict("tell(a);tell(b);tell(c)", "Reach #c=1", depth = 2) shouldBe Unknown
    }

    it should "reach: the present is evaluated for free, even with depth = 0" in {
        checkVerdict("tell(t)", "Reach #t=0", depth = 0) shouldBe Proven
        checkVerdict("tell(t)", "Reach #t=1", depth = 0) shouldBe Unknown
    }

    it should "next: requires at least one unit of depth" in {
        checkVerdict("tell(a)", "Next #a=1", depth = 0) shouldBe Unknown
        checkVerdict("tell(a)", "Next #a=1", depth = 1) shouldBe Proven
    }

    it should "until: proven within budget, unknown when the budget runs out first" in {
        checkVerdict("tell(a);tell(b);tell(c)", "(#c=0) Until (#c=1)", depth = 2) shouldBe Unknown
        checkVerdict("tell(a);tell(b);tell(c)", "(#c=0) Until (#c=1)", depth = 3) shouldBe Proven
    }

    it should "distinguishes a genuine refutation from an inconclusive bounded search" in {
        // Deadlock: no successor at all, so Next is false regardless of depth.
        checkVerdict("get(a)", "Next #a=0") shouldBe Refuted
        // A successor exists but the budget is too small to look at it: unknown, not false.
        checkVerdict("tell(a)", "Next #a=0", depth = 0) shouldBe Unknown
    }
}
