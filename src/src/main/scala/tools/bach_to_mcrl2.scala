/***********************************************************************

 Copyright (c) 2019 Jean-Marie Jacquet and the CoordiNam Lab members
 (University of Namur, Belgium)

 Permission is hereby granted, free of charge, to any person obtaining
 a copy of this software and associated documentation files (the
 "Software"), to deal in the Software without restriction, including
 without limitation the rights to use, copy, modify, merge, publish,
 distribute, sublicense, and/or sell copies of the Software, and to
 permit persons to whom the Software is furnished to do so, subject to
 the following conditions:

 The above copyright notice and this permission notice shall be
 included in all copies or substantial portions of the Software.

 THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND.

************************************************************************/

package tools

import ab_data._
import ab_parser._

/**
 * Static analysis utilities for Bach programs.
 *
 * This object is responsible for extracting the set of tuple constructor types appearing in a Bach program. 
 * This is used to declare the Elem sort in mCRL2 translation.
 */
object BachTupleAnalysis {

    type TypeEnv = Map[String, String]

    /**
     * Computes the set of tuple constructor types used in all procedure bodies.
     * @param procs List of procedures to analyze
     * @param globalTypeEnv Global type environment mapping atomic symbols
     *                      (declared in `set` definitions) to their set names
     * @return Set of tuple constructor type strings (e.g., "person(String,Int)")
     */
    def collectTupleTypesFromProcedures(
        procs: List[AB_Abs_Proc],
        globalTypeEnv: TypeEnv
    ): Set[String] =
        procs.flatMap {
            case AB_Proc_Def(_, procArgs, body) =>
                val localTypeEnv: TypeEnv = procArgs.toMap
                collectTupleTypesFromAgent(body, globalTypeEnv, localTypeEnv)
            case _ => Nil
        }.toSet

    /**
     * Collects tuple constructor types appearing in a Bach agent.
     * @param ag Bach agent to analyze
     * @param globalTypeEnv Global type environment mapping atomic symbols
     *                     (declared in `set` definitions) to their set names
     * @param localTypeEnv Local type environment mapping procedure arguments to their set names
     * @return Set of tuple constructor type strings (e.g., "person(String,Int)")
     */
    private def collectTupleTypesFromAgent(
        ag: AB_AG,
        globalTypeEnv: TypeEnv,
        localTypeEnv: TypeEnv
    ): Set[String] = ag match {

        case AB_AST_Primitive(p, _) =>
        Set(tupleTypeOfPrimitive(p, globalTypeEnv, localTypeEnv))

        case AB_IF_THEN_Agent(_, a) =>
        collectTupleTypesFromAgent(a, globalTypeEnv, localTypeEnv)

        case AB_IF_THEN_ELSE_Agent(_, a1, a2) =>
        collectTupleTypesFromAgent(a1, globalTypeEnv, localTypeEnv) ++
        collectTupleTypesFromAgent(a2, globalTypeEnv, localTypeEnv)

        case AB_AST_SEQ_Agent(a, b) =>
        collectTupleTypesFromAgent(a, globalTypeEnv, localTypeEnv) ++
        collectTupleTypesFromAgent(b, globalTypeEnv, localTypeEnv)

        case AB_AST_CHOICE_Agent(a, b) =>
        collectTupleTypesFromAgent(a, globalTypeEnv, localTypeEnv) ++
        collectTupleTypesFromAgent(b, globalTypeEnv, localTypeEnv)

        case AB_AST_PARA_Agent(a, b) =>
        collectTupleTypesFromAgent(a, globalTypeEnv, localTypeEnv) ++
        collectTupleTypesFromAgent(b, globalTypeEnv, localTypeEnv)

        // For a generalized choice, extend the local type environment
        case AB_AST_GEN_CHOICE_Agent(varsInSets, body) =>
        val extendedEnv =
            varsInSets.collect {
            case AB_VAR_IN_SET(v, s) => v -> s
            }.toMap
        collectTupleTypesFromAgent(body, globalTypeEnv, localTypeEnv ++ extendedEnv)

        case AB_AST_Proc_Call(_, _) =>
        Set.empty // handled separately at procedure level

        case _ => Set.empty
    }

    /**
     * Computes the tuple type manipulated by a primitive operation.
     * @param p Primitive operation (Tell, Get, Ask, Nask)
     * @param globalTypeEnv Global type environment mapping atomic symbols
     *                     (declared in `set` definitions) to their set names
     * @param localTypeEnv Local type environment mapping procedure arguments to their set names
     * @return Tuple constructor type string (e.g., "person(String,Int)"),
     */
    private def tupleTypeOfPrimitive(
        p: AB_Primitive,
        globalTypeEnv: TypeEnv,
        localTypeEnv: TypeEnv
    ): String = p match {
        case AB_Tell(s) => typeOfStructuredItem(s, globalTypeEnv, localTypeEnv)
        case AB_Ask(s)  => typeOfStructuredItem(s, globalTypeEnv, localTypeEnv)
        case AB_Get(s)  => typeOfStructuredItem(s, globalTypeEnv, localTypeEnv)
        case AB_Nask(s) => typeOfStructuredItem(s, globalTypeEnv, localTypeEnv)
        case _          => ""
    }

    /**
     * Computes the type of a structured item, taking variable scoping into account.
     * @param si Structured item to analyze
     * @param globalTypeEnv Global type environment mapping atomic symbols
     *                    (declared in `set` definitions) to their set names
     * @param localTypeEnv Local type environment mapping procedure arguments to their set names
     * @return Type string (e.g., "person(String,Int)")
     */
    private def typeOfStructuredItem(
        si: AB_SI_ELM,
        globalTypeEnv: TypeEnv,
        localTypeEnv: TypeEnv
    ): String = si match {

        // Atomic symbol: look up in local, then global environment, or return "UnknownType"
        case AB_SI_ATOMIC(functor) =>
        localTypeEnv.getOrElse(functor,
            globalTypeEnv.getOrElse(functor, "UnknownType"))

        // Composed structured item : recursively compute argument types
        case AB_SI_COMPOSED(functor, args) =>
        val argTypes =
            args.map(a => typeOfStructuredItem(a, globalTypeEnv, localTypeEnv))
        s"$functor(${argTypes.mkString(",")})"
    }
    }

/*
 * Bach to mCRL2 translator 
 */
object BachToMCRL2 {

  // Indent helper
  private def indent2(s: String): String =
    s.linesIterator.map("\t\t" + _).mkString("\n")

  /* ---------------- Agent translation ---------------- */

  private def translateAgent(ag: AB_AG): String = ag match {
    case AB_AST_Primitive(p, _) => translatePrimitive(p)
    case AB_IF_THEN_Agent(c, a) =>
      s"\n(${translateCond(c)}) ->\n \t(${translateAgent(a)})\n"
    case AB_IF_THEN_ELSE_Agent(c, ai, aii) =>
      s"\n(${translateCond(c)}) ->\n \t(${translateAgent(ai)})\n <>\n \t(${translateAgent(aii)})\n"
    case AB_AST_SEQ_Agent(a,b) =>
      s"${translateAgent(a)} . ${translateAgent(b)}"
    case AB_AST_CHOICE_Agent(a,b) =>
      s"(${translateAgent(a)} + ${translateAgent(b)})"
    case AB_AST_PARA_Agent(a,b) =>
      s"(${translateAgent(a)} || ${translateAgent(b)})"
    case AB_AST_GEN_CHOICE_Agent(vars, body) =>
      translateGenChoice(vars, body)
    case AB_AST_Proc_Call(pn,args) =>
      if (args.isEmpty) pn
      else s"$pn(${args.map(_.ab_toString).mkString(",")})"
    case _ =>
      "% case not handled in translator"
  }

  private def translatePrimitive(p: AB_Primitive): String = p match {
    case AB_Tell(s)  => s"tell(${s.ab_toString})"
    case AB_Ask(s)   => s"ask(${s.ab_toString})"
    case AB_Get(s)   => s"get(${s.ab_toString})"
    case AB_Nask(s)  => s"nask(${s.ab_toString})"
    case AB_MTell(l) => l.map(x => s"tell(${x.ab_toString})").mkString(" + ")
    case _           => "% primitive not handled"
  }

  private def translateGenChoice(
      varsInSets: List[AB_VAR_IN_SET],
      body: AB_AG
  ): String = {
    val args = varsInSets.map { case AB_VAR_IN_SET(n,s) => s"$n:$s" }
    s"sum ${args.mkString(", ")}.\n\t${translateAgent(body)}"
  }

  /* ---------------- Conditions ---------------- */

  private def translateRelop(r: String): String = r match {
    case "="  => "=="
    case "!=" => "!="
    case "<"  => "<"
    case "<=" => "<="
    case ">"  => ">"
    case ">=" => ">="
    case _    => ""
  }

  private def translateCond(c: AG_COND): String = c match {
    case COND_COMPI("!", arg) =>
      s"! (${translateCond(arg)})"
    case COND_ATOMIC(op,a,b) =>
      s"${a.ab_toString} ${translateRelop(op)} ${b.ab_toString}"
    case COND_COMPII(op,a,b) =>
      val mop = Map("&" -> "&&", "|" -> "||").getOrElse(op, op)
      s"(${translateCond(a)}) $mop (${translateCond(b)})"
    case _ => ""
  }

  /* ---------------- Sets ---------------- */

  private def translateSetToMCRL2(s: AB_SET): String = s match {
    case AB_SET_DEF("Int", _) => "\t%Int"
    case AB_SET_DEF("Nat", _) => "\t%Nat"
    case AB_SET_DEF(name, elems) =>
      s"\t$name = struct ${elems.mkString(" | ")};"
    case _ => ""
  }

  /* ---------------- Program translation ---------------- */

  def translatePrgm(prg: (Any,Any,Any,Any,Any,Any)): String = {

    def collectList[T](opt: Any): List[T] = opt match {
      case Some(l: List[_]) => l.collect { case t: T => t }
      case l: List[_]      => l.collect { case t: T => t }
      case _               => Nil
    }

    val (aboptset, aboptmap, abopteqn, _, aboptproc, _) = prg

    val sets = collectList[AB_SET](aboptset)
    val maps = collectList[(String,String,String)](aboptmap)
    val procs = collectList[AB_Abs_Proc](aboptproc)

    val globalTypeEnv: Map[String,String] =
      sets.flatMap {
        case AB_SET_DEF(n, elems) => elems.map(_ -> n)
        case _ => Nil
      }.toMap

    val elemTypes =
      BachTupleAnalysis.collectTupleTypesFromProcedures(procs, globalTypeEnv)

    val elemDecl =
      if (elemTypes.nonEmpty)
        s"\tElem = struct\n${elemTypes.map(t => s"\t\t$t").mkString(" |\n")};\n\n\tBB = Bag(Elem);\n"
      else
        "\n\tBB = Bag(Elem);\n"

    val mapBody = maps.map { case (n,s,t) => s"\t$n: $s -> $t;" }.mkString("\n")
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

    val otherProcs = procs.collect {
      case AB_Proc_Def(name, args, body) =>
        val argsDecl = args.map { case (n,t) => s"$n: $t" }.mkString(", ")
        val header = if (args.isEmpty) name else s"$name($argsDecl)"
        s"\t$header =\n" + indent2(translateAgent(body)) + ";\n\n"
    }.mkString("")

    val procsTranslated = Seq(blackboardProc, otherProcs).filter(_.nonEmpty).mkString("\n\n")

    val init=
      "init\n"+
      "\tallow({Told, Got, Asked, Nasked},\n"+
      "\t\tcomm({\n"+
      "\t\t\ttb|tell -> Told,\n\t\t\tgb|get  -> Got,\n\t\t\tab|ask  -> Asked,\n\t\t\tnab|nask -> Nasked\n"+
      "\t\t},\n"+
      "\t\tBlackboard({:}) \n\t\t|| %... Enter  your agents\n"+
      "\t\t)\n"+
      "\t);\n"

    "% mCRL2 generated from Bach !\n" +
      sets.map(translateSetToMCRL2).mkString("sort\n", "\n", "\n") +
      elemDecl +
      "\n" + mapTranslated +
        "\n" + eqnsTranslated +
        "\n" + actTranslated +
        "\n" + procsTranslated +
        "\n" + init

  }
}
