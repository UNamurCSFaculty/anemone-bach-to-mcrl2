/***********************************************************************

 Copyright (c) 2019 Jean-Marie Jacquet and the CoordiNam Lab members
 (University of Namur, Belgium)

 Permission is hereby granted, free of charge, to any person obtaining
 a  copy of  this  software and  associated  documentation files  (the
 "Software"), to  deal in the Software  without restriction, including
 without limitation the  rights to use, copy,  modify, merge, publish,
 distribute, sublicense,  and/or sell copies  of the Software,  and to
 permit persons to whom the Software is furnished to do so, subject to
 the following conditions:
 
 The  above  copyright notice  and  this  permission notice  shall  be
 included in all copies or substantial portions of the Software.
 
 THE  SOFTWARE IS  PROVIDED "AS  IS",  WITHOUT WARRANTY  OF ANY  KIND,
 EXPRESS OR  IMPLIED, INCLUDING BUT  NOT LIMITED TO THE  WARRANTIES OF
 MERCHANTABILITY,    FITNESS   FOR    A    PARTICULAR   PURPOSE    AND
 NONINFRINGEMENT. IN NO  EVENT SHALL THE AUTHORS  OR COPYRIGHT HOLDERS
 BE LIABLE  FOR ANY CLAIM, DAMAGES  OR OTHER LIABILITY, WHETHER  IN AN
 ACTION OF  CONTRACT, TORT OR  OTHERWISE, ARISING  FROM, OUT OF  OR IN
 CONNECTION WITH  THE SOFTWARE  OR THE  USE OR  OTHER DEALINGS  IN THE
 SOFTWARE.
 
************************************************************************/

package tools

/**
 * Translates Bach temporal properties into mCRL2 verification artifacts.
 *
 * In Bach, temporal properties are expressed using three operators (Reach, Until, Next) 
 * over shared-space predicates of the form "#tuple op value". 
 * Because mCRL2 requires explicit typing of all observable actions, 
 * this translation introduces BB_-prefixed observable actions emitted by 
 * the Blackboard process whenever the corresponding predicate holds on its contents.
 */
object ProofTranslation {

  /**
   * The result of translating a Bach temporal property.
   *
   * @param act      the BB_-prefixed action to add to the act block
   * @param bbBranch the guarded branch to add inside proc Blackboard
   * @param allow    the action name(s) to add to the allow set in init
   * @param formula  complete mu-calculus formula
   */
  case class TranslationResult(act: String, bbBranch: String, allow: String, formula: String)

  /**
   * Converts a Bach predicate string into a mCRL2 action identifier.
   * E.g : "#success>=2 & #failure=0"  ->  "success_gte_2_and_failure_eq_0"
   *
   * @param pred  raw predicate string (may contain spaces, #, &, |,...)
   * @return      new action name.
   */
  def predicateToActionName(pred: String): String =
    pred.trim
      .replaceAll("\\s+", "")
      .replace("#", "")
      .replace(">=", "_gte_")
      .replace("<=", "_lte_")
      .replace("=",  "_eq_")
      .replace(">",  "_gt_")
      .replace("<",  "_lt_")
      .replace("&",  "_and_")
      .replace("|",  "_or_")
      .replaceAll("[^a-zA-Z0-9_]", "_")
      .replaceAll("_+", "_")
      .stripSuffix("_")
      .stripPrefix("_")

  /**
   * Translates a single atomic Bach predicate of the form "#tuple op value"
   * into the corresponding mCRL2 Blackboard guard expression (first part of the bbBranch artifact).
   *
   * The Bach "#" symbol refers to the count of a tuple in the shared space.
   * So, in the generated mCRL2 code this is expressed via the built-in "count" function on the represenation of the shared space (myBB).
   * Example:  "#success>=2"  ->  "count(success, myBB) >= 2"
   *
   * Returns a mCRL2 comment if the predicate cannot be parsed.
   *
   * @param pred  a single atomic predicate string (no & or |)
   * @return      mCRL2 guard expression string 
   */
  def singlePredicateToGuard(pred: String): String = {
    val pattern = "#([a-zA-Z_][a-zA-Z0-9_,()]*)(>=|<=|>|<|=)([0-9]+)".r
    pattern.findFirstMatchIn(pred.trim) match {
      case Some(m) =>
        val tuple = m.group(1)
        val op    = if (m.group(2) == "=") "==" else m.group(2) // syntax change: mCRL2 uses ""=="" for equality
        val value = m.group(3)
        s"count($tuple, myBB) $op $value"
      case None => s"/* could not parse: ${pred.trim} */"
    }
  }

  /**
   * Translates a possibly *compound* Bach predicate into a mCRL2 guard expression.
   * E.g:
   *   "#a=1"                ->  "count(a, myBB) == 1"
   *   "#a=1 & #b=0"         ->  "(count(a, myBB) == 1 && count(b, myBB) == 0)"
   *   "#a=1 | #b>=2"        ->  "count(a, myBB) == 1 || count(b, myBB) >= 2"
   *   "#a=1 & #b=0 | #c>0"  ->  "(count(a,myBB)==1 && count(b,myBB)==0) || count(c,myBB)>0"
   *
   * @param pred  compound or atomic predicate string
   * @return      mCRL2 boolean guard expression  ()
   */
  def predicateToGuard(pred: String): String = {
    val orClauses = pred.split("\\|").map(_.trim)
    orClauses.map { clause =>
      val andParts = clause.split("&").map(_.trim).map(singlePredicateToGuard)
      if (andParts.length > 1) "(" + andParts.mkString(" && ") + ")"
      else andParts.mkString
    }.mkString(" || ")
  }

  /**
   * Parses a Bach temporal property 
   * and produces the mCRL2 artifacts needed for verification.
   *
   * Supported operators and their μ-calculus translations:
   *   Reach φ          ->  <true*> <BB_φ> true
   *   Next  φ          ->  <true>  <BB_φ> true
   *   φ1 Until φ2      ->  mu X. (<BB_φ2> true || (<BB_φ1> true && <true> X))
   *
   * @param input  raw user input string
   * @return       TranslationResult with all four generated artifacts,
   *               or an error message in the formula field if parsing fails
   */
  def translate(input: String): TranslationResult = {
    val trimmed = input.trim
    val reachPat = "(?i)Reach\\s+(.+)".r
    val nextPat = "(?i)Next\\s+(.+)".r
    val untilPat = "(?i)\\((.+)\\)\\s+Until\\s+\\((.+)\\)".r

    trimmed match {
      case untilPat(phi1, phi2) =>
        val n1 = "BB_" + predicateToActionName(phi1)
        val n2 = "BB_" + predicateToActionName(phi2)
        val g1 = predicateToGuard(phi1)
        val g2 = predicateToGuard(phi2)
        TranslationResult(
          act      = s"$n1;\n$n2;",
          bbBranch = s"+ ($g1) -> $n1 . Blackboard(myBB)\n+ ($g2) -> $n2 . Blackboard(myBB)",
          allow    = s"$n1, $n2",
          formula  = s"mu X. (<$n2> true || (<$n1> true && <true> X))"
        )

      case reachPat(pred) =>
        val name  = "BB_" + predicateToActionName(pred)
        val guard = predicateToGuard(pred)
        TranslationResult(
          act      = s"$name;",
          bbBranch = s"+ ($guard) -> $name . Blackboard(myBB)",
          allow    = name,
          formula  = s"<true*> <$name> true"
        )

      case nextPat(pred) =>
        val name  = "BB_" + predicateToActionName(pred)
        val guard = predicateToGuard(pred)
        TranslationResult(
          act      = s"$name;",
          bbBranch = s"+ ($guard) -> $name . Blackboard(myBB)",
          allow    = name,
          formula  = s"<true> <$name> true"
        )

      case _ =>
        TranslationResult(
          act      = "",
          bbBranch = "",
          allow    = "",
          formula  = "Unrecognized format.\n Please use:\n  Reach <pred>\n  Next <pred>\n  (<pred1>) Until (<pred2>)"
        )
    }
  }
}
