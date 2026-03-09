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

import ab_data._
import ab_parser._


/* Object allowing to translate Bach programs into mcrl2 programs */
object BachToMCRL2 {

    /* 
    * Compute the type of the tuple involved in a primitive operation (tell,get,ask,nask).
    * Parameters:
    * - p: Bach program to translate
    * - typesTable: Table containing the sets declared in the "set" section
    * - localScope: Local scope for variables declared in generalized choice constructs or procedure arguments
    */
    private def tupleTypeFromPrimitive(
                                    p: AB_Primitive,
                                    typeTable: Map[String,String],
                                    localScope: Map[String,String] = Map.empty): String = p match {
        case AB_Tell(s)  => typeFromSI(s, typeTable, localScope)
        case AB_Ask(s)   => typeFromSI(s, typeTable, localScope)
        case AB_Get(s)   => typeFromSI(s, typeTable, localScope)
        case AB_Nask(s)  => typeFromSI(s, typeTable, localScope)
        case _           => ""
    }


    /* 
    * Compute the type of a structured item (SI).
    * First, check if the functor is a variable in local scope, then in the global type table.
    * Parameters:
    * - si: Structured item to compute the type from
    * - typesTable: Table containing the sets declared in the "set" section
    * - localScope: Local scope for variables declared in generalized choice constructs or procedure arguments
     */
    private def typeFromSI(si: AB_SI_ELM, typeTable: Map[String,String], localScope: Map[String,String] = Map.empty): String = si match {
        // Atomic SI
        // Check if the functor is a variable in local scope first, then in the global type table
        case AB_SI_ATOMIC(functor) =>
            localScope.getOrElse(functor, typeTable.getOrElse(functor, "UnknownType"))

        // Composed SI (with arguments)
        // Build the type recursively
        case AB_SI_COMPOSED(functor, args) =>
            val argsTypes = args.map(a => typeFromSI(a, typeTable, localScope))

        s"$functor(${argsTypes.mkString(",")})"
    }

    /*
    * Compute the set of tuple types involved in an agent.
    * Parameters:
    * - ag: Bach agent to translate
    * - typeTable: Table containing the sets declared in the "set" section
    * - localScope: Local scope for variables declared in generalized choice constructs or procedure arguments
    */
    private def tuplesFromAgentWithTypes(ag: AB_AG, typeTable: Map[String,String], localScope: Map[String,String] = Map.empty): Set[String] = ag match {
        
        case AB_AST_Primitive(p, _) => Set(tupleTypeFromPrimitive(p, typeTable, localScope))
        case AB_IF_THEN_Agent(_, a) => tuplesFromAgentWithTypes(a, typeTable, localScope)
        case AB_IF_THEN_ELSE_Agent(_, a1, a2) => 
            tuplesFromAgentWithTypes(a1, typeTable, localScope) ++ tuplesFromAgentWithTypes(a2, typeTable, localScope)
        case AB_AST_SEQ_Agent(a, b) => 
            tuplesFromAgentWithTypes(a, typeTable, localScope) ++ tuplesFromAgentWithTypes(b, typeTable, localScope)
        case AB_AST_CHOICE_Agent(a, b) => 
            tuplesFromAgentWithTypes(a, typeTable, localScope) ++ tuplesFromAgentWithTypes(b, typeTable, localScope)
        case AB_AST_PARA_Agent(a, b) => 
            tuplesFromAgentWithTypes(a, typeTable, localScope) ++ tuplesFromAgentWithTypes(b, typeTable, localScope)

        // Generalized choice: extend the local scope with the variables declared
        case AB_AST_GEN_CHOICE_Agent(varsInSets, body) =>
            val newScope = varsInSets.collect {
                case v: AB_VAR_IN_SET => v.ab_varN -> v.ab_sname
            }.toMap
            tuplesFromAgentWithTypes(body, typeTable, localScope ++ newScope)
        case AB_AST_Proc_Call(_, _) => Set.empty // No needed to process procedure calls here, as they will be processed separately
        case _ => Set.empty
    }

  private def tuplesFromProceduresWithTypes(procs: List[AB_Abs_Proc], typeTable: Map[String,String]): Set[String] =
    procs.flatMap {
      case AB_Proc_Def(_, procArgs, body) =>
        val argScope: Map[String,String] = procArgs.toMap
        tuplesFromAgentWithTypes(body, typeTable, argScope).toList
      case _ => Nil
    }.toSet

  // Indent each line twice
  private def indent2(s: String): String =
    s.linesIterator.map("\t\t" + _).mkString("\n")

  // Translate Bach agent into mCRL2 agent
  private def translateAgent(ag: AB_AG): String = ag match {
    case AB_AST_Primitive(p, _) => translatePrimitive(p)
    case AB_IF_THEN_Agent(c, a) =>
      s"\n(${translateCond(c)}) ->\n \t(${translateAgent(a)})\n"
    case AB_IF_THEN_ELSE_Agent(c, ai, aii) =>
      s"\n(${translateCond(c)}) ->\n \t(${translateAgent(ai)})\n <>\n \t(${translateAgent(aii)})\n"
    case AB_AST_SEQ_Agent(a,b) => s"${translateAgent(a)} . ${translateAgent(b)}"
    case AB_AST_CHOICE_Agent(a,b) => s"(${translateAgent(a)} + ${translateAgent(b)})"
    case AB_AST_PARA_Agent(a,b) => s"(${translateAgent(a)} || ${translateAgent(b)})"
    case AB_AST_GEN_CHOICE_Agent(varsInSets, ag) => translateGenChoice(varsInSets, ag)
    case AB_AST_Proc_Call(pn,args) => s"${pn}(${args.map(_.ab_toString).mkString(",")})"
    case _ => "% case not handled in translator"
  }

  private def translatePrimitive(p: AB_Primitive): String = p match {
    case AB_Tell(s) => s"tell(${s.ab_toString})"
    case AB_Ask(s) => s"ask(${s.ab_toString})"
    case AB_Get(s) => s"get(${s.ab_toString})"
    case AB_MTell(ls) => ls.map(x => s"tell(${x.ab_toString})").mkString(" + ")
    case _ => "% primitive not handled"
  }

  private def translateRelop(r: String): String = r match {
    case "="  => "=="
    case "!=" => "!="
    case "<"  => "<"
    case "<=" => "<="
    case ">"  => ">"
    case ">=" => ">="
    case _ => ""
  }

  private def translateGenChoice(varsInSets: List[AB_VAR_IN_SET], body: AB_AG): String = {
    val args = varsInSets.map { case AB_VAR_IN_SET(name, sname) => s"$name:$sname" }
    val sumHeader = "sum " + args.mkString(", ") + ".\n"
    val bodyS = translateAgent(body)
    s"$sumHeader \t ${bodyS}"
  }

  private def translateCond(c: ab_data.AG_COND): String = c match {
    case COND_COMPI("!", arg) => s"! (${translateCond(arg)})"
    case COND_ATOMIC(relop,argi,argii) => s"${argi.ab_toString} ${translateRelop(relop)} ${argii.ab_toString}"
    case COND_COMPI(op, arg) => s"${op}(${translateCond(arg)})"
    case COND_COMPII(op, a, b) =>
      val opMap = Map("&" -> "&&", "|" -> "||")
      val opS = opMap.getOrElse(op, op)
      s"(${translateCond(a)}) $opS (${translateCond(b)})"
    case _ => ""
  }

  private def translateSetToMCRL2(s: AB_SET): String = s match {
    case AB_SET_DEF("Int", _) => "\t%Int"
    case AB_SET_DEF("Nat", _) => "\t%Nat"
    case AB_SET_DEF(name, elems) =>
      val elemsStr = elems.mkString(" | ")
      s"\t$name = struct $elemsStr;"
    case _ => ""
  }

  def translatePrgm(prg: (Any,Any,Any,Any,Any,Any)): String = {
    val (aboptset, aboptmap, abopteqn, aboptscene, aboptproc, aboptrule) = prg

    def collectList[T](opt: Any): List[T] = opt match {
      case Some(l: List[_]) => l.collect { case t: T => t }
      case l: List[_]       => l.collect { case t: T => t }
      case _ => Nil
    }

    val abSetList   = collectList[AB_SET](aboptset)
    val mapList     = collectList[(String,String,String)](aboptmap)
    val eqnList     = collectList[AB_MAP_EQ](abopteqn)
    val procList    = collectList[AB_Abs_Proc](aboptproc)

    val header = "% mCRL2 generated from Bach !\n"

    val setsTranslated =
      Option(abSetList)
        .filter(_.nonEmpty)
        .map(_.map(translateSetToMCRL2).mkString("sort\n", "\n", "\n"))
        .getOrElse("")

    val typeTable: Map[String,String] = abSetList.flatMap {
      case AB_SET_DEF(name, elems) => elems.map(e => e -> name)
      case _ => Nil
    }.toMap

    val elemSet =
      Option(procList)
        .filter(_.nonEmpty)
        .map { procs =>
          val tuples = tuplesFromProceduresWithTypes(procs, typeTable)
          val constructors = tuples.map(t => s"\t\t$t").mkString(" |\n")
          if (tuples.nonEmpty) s"\tElem = struct\n$constructors;\n\n\tBB = Bag(Elem);\n"
          else "\n\n\tBB = Bag(Elem);\n"
        }.getOrElse("\n\n\tBB = Bag(Elem);\n")

    val mapBody = mapList.map { case (n,s,t) => s"\t$n: $s -> $t;" }.mkString("\n")
    val mapTranslated = if (mapBody.nonEmpty) s"map\n$mapBody\n" else ""

    val eqnsTranslated = abopteqn match {
      case None => ""
      case l: List[_] =>
        l.headOption match {
          case Some(_: ab_data.AB_MAP_EQ) =>
            val defs = l.asInstanceOf[List[ab_data.AB_MAP_EQ]].map {
              case ab_data.AB_MAP_EQ(lhs, rhs) => s"\t${lhs.ab_toString} = ${rhs.ab_toString};"
            }.mkString("\n")
            if (defs.nonEmpty) s"eqn\n$defs\n" else ""
          case _ => ""
        }
    }

    val actTranslated = 
      "act\n" +
      "\ttell, get, ask, nask: Elem;\n" +
      "\ttb, gb, ab, nab: Elem;\n" +
      "\tTold, Got, Asked, Nasked: Elem;\n"

    val blackboardProc =
      "proc\n\tBlackboard(myBB: BB) =\n\t\tsum x: Elem. tb(x) . Blackboard(myBB + {x:1}) +\n\t\tsum x: Elem. (count(x,myBB) > 0) -> gb(x) . Blackboard(myBB - {x:1}) +\n\t\tsum x: Elem. (count(x,myBB) > 0) -> ab(x) . Blackboard(myBB) +\n\t\tsum x: Elem. (count(x,myBB) == 0) -> nab(x) . Blackboard(myBB);"

    val otherProcs = procList.collect {
      case AB_Proc_Def(name, args, body) =>
        val argsDecl = args.map { case (n,t) => s"$n: $t" }.mkString(", ")
        s"\t$name($argsDecl) =\n" + indent2(translateAgent(body)) + ";\n\n"
    }.mkString("")

    val procsTranslated = Seq(blackboardProc, otherProcs).filter(_.nonEmpty).mkString("\n\n")

    val init=
      "init\n"+
      "\tallow({Told, Got, Asked, Nasked},\n"+
      "\t\tcomm({\n"+
      "\t\t\ttb|tell -> Told,\n\t\t\tgb|get  -> Got,\n\t\t\tab|ask  -> Asked,\n\t\t\tnab|nask -> Nasked\n"+
      "\t\t},\n"+
      "\t\tBlackboard({:}) \n\t\t|| %... Entre  your agents\n"+
      "\t\t)\n"+
      "\t);\n"

    header + setsTranslated + "\n" + elemSet + "\n" + mapTranslated + "\n" + eqnsTranslated + "\n" + actTranslated + "\n" + procsTranslated + "\n" + init 
  }
}
