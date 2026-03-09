package tools

import ab_data._
import ab_parser._


object BachToMCRL2cd {



  private def typeFromSI(si: AB_SI_ELM, typeTable: Map[String,String], localScope: Map[String,String] = Map.empty): String = si match {
    case AB_SI_ATOMIC(functor) =>
      // Cherche d'abord dans le scope local, puis dans le typeTable global
      localScope.getOrElse(functor, typeTable.getOrElse(functor, "UnknownType"))

    case AB_SI_COMPOSED(functor, args) =>
      val argsTypes = args.map(a => typeFromSI(a, typeTable, localScope))
      s"$functor(${argsTypes.mkString(",")})"
  }



  private def tuplesFromPrimitive(p: AB_Primitive): Set[String] = p match {
    case AB_Tell(s)  => Set(s.ab_toString)
    case AB_Ask(s)   => Set(s.ab_toString)
    case AB_Get(s)   => Set(s.ab_toString)
    case AB_Nask(s)  => Set(s.ab_toString)
    case _           => Set.empty
  }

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

  case AB_AST_GEN_CHOICE_Agent(varsInSets, body) =>
    // Construire un scope local pour les variables du sum
    val newScope = varsInSets.collect {
      case v: AB_VAR_IN_SET =>
        val name = v.ab_varN
        val sname = v.ab_sname
        name -> sname
    }.toMap
    tuplesFromAgentWithTypes(body, typeTable, localScope ++ newScope)

  case AB_AST_Proc_Call(_, args) =>
    // On pourrait aussi ajouter les arguments si nécessaire
    Set.empty

  case _ => Set.empty
}



  private def tuplesFromAgent(ag: AB_AG): Set[String] = ag match {
    case AB_AST_Primitive(p, _) =>
      tuplesFromPrimitive(p)

    case AB_IF_THEN_Agent(_, a) =>
      tuplesFromAgent(a)

    case AB_IF_THEN_ELSE_Agent(_, a1, a2) =>
      tuplesFromAgent(a1) ++ tuplesFromAgent(a2)

    case AB_AST_SEQ_Agent(a, b) =>
      tuplesFromAgent(a) ++ tuplesFromAgent(b)

    case AB_AST_CHOICE_Agent(a, b) =>
      tuplesFromAgent(a) ++ tuplesFromAgent(b)

    case AB_AST_PARA_Agent(a, b) =>
      tuplesFromAgent(a) ++ tuplesFromAgent(b)

    case AB_AST_GEN_CHOICE_Agent(_, body) =>
      tuplesFromAgent(body)

    case AB_AST_Proc_Call(_, _) =>
      Set.empty

    case _ =>
      Set.empty
  }

  private def tuplesFromProcedures(procs: List[AB_Abs_Proc]): Set[String] =
    procs.collect {
      case AB_Proc_Def(_, _, body) => tuplesFromAgent(body)
    }.flatten.toSet


  private def tupleTypeFromPrimitive(p: AB_Primitive, typeTable: Map[String,String]): String = p match {
    case AB_Tell(s)  => typeFromSI(s, typeTable)
    case AB_Ask(s)   => typeFromSI(s, typeTable)
    case AB_Get(s)   => typeFromSI(s, typeTable)
    case AB_Nask(s)  => typeFromSI(s, typeTable)
    case _           => ""
  }


  private def tupleTypeFromPrimitive(p: AB_Primitive, typeTable: Map[String,String], localScope: Map[String,String]): String = p match {
    case AB_Tell(s)  => typeFromSI(s, typeTable, localScope)
    case AB_Ask(s)   => typeFromSI(s, typeTable, localScope)
    case AB_Get(s)   => typeFromSI(s, typeTable, localScope)
    case AB_Nask(s)  => typeFromSI(s, typeTable, localScope)
    case _           => ""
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
    case AB_AST_Primitive(p, _) => 
      translatePrimitive(p)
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
    case AB_AST_GEN_CHOICE_Agent(varsInSets, ag) =>
      translateGenChoice(varsInSets, ag)
    case AB_AST_Proc_Call(pn,args) => 
      s"${pn}(${args.map(_.ab_toString).mkString(",")})"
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

  // translate sum/generator agent into mCRL2-like sum x:D. <body>
  private def translateGenChoice(varsInSets: List[AB_VAR_IN_SET], body: AB_AG): String = {
    val args = varsInSets.map {
      case AB_VAR_IN_SET(name, sname) => s"$name:$sname"
    }

    val sumHeader = "sum " + args.mkString(", ") + ".\n"
    val bodyS = translateAgent(body)
    s"$sumHeader \t ${bodyS}"
  }
 
  // Translate conditions
  private def translateCond(c: ab_data.AG_COND): String = {
    c match {
      // negation before a argument
      case COND_COMPI("!", arg) => s"! (${translateCond(arg)})"
      // Boolean expression (e.g (a != b))
      case COND_ATOMIC(relop,argi,argii) =>
        s"${argi.ab_toString} ${translateRelop(relop)} ${argii.ab_toString}"
      // unitary operator on one argument (e.g., !arg)
      case COND_COMPI(op, arg) => s"${op}(${translateCond(arg)})"
      // binary operator
      case COND_COMPII(op, a, b) =>
        val opMap = Map("&" -> "&&", "|" -> "||")
        val opS = opMap.getOrElse(op, op)
        s"(${translateCond(a)}) $opS (${translateCond(b)})"
    case _ => ""
    }
  }


  private def translateSetToMCRL2(s: AB_SET): String = s match {
    case AB_SET_DEF("Int", _) => "%Int"
    case AB_SET_DEF("Nat", _) => "%Nat"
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

    // Build type table from set definitions
    val typeTable: Map[String,String] = abSetList.flatMap {
        case AB_SET_DEF(name, elems) => elems.map(e => e -> name)
        case _ => Nil
      }.toMap

    // Set of all elements used in the procedures (used by the Blackboard)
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
              case ab_data.AB_MAP_EQ(lhs, rhs) =>
                s"\t${lhs.ab_toString} = ${rhs.ab_toString};"
            }.mkString("\n")
            defs match {
              case s if s.nonEmpty => s"eqn\n$s\n"
              case _ => ""
            }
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