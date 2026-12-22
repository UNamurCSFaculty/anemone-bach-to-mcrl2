lazy val commonSettings = Seq(
  name := "Anemone",
  organization := "org.coordinam",
  version := "1.0",
  scalaVersion := "2.12.8",
  scalacOptions ++= Seq("-encoding", "UTF-8")
)

scalacOptions ++= Seq("-encoding", "UTF-8")

libraryDependencies ++= Seq(
  // Parser combinators
  "org.scala-lang.modules" %% "scala-parser-combinators" % "1.1.2",

  // Scala Swing
  "org.scala-lang.modules" %% "scala-swing" % "2.1.1",

  // Processing core
  "org.processing" % "core" % "3.3.7",

  // ScalaTest
  "org.scalatest" %% "scalatest" % "3.2.17" % Test
)


lazy val abData = (project in file("ab_data"))
  .settings(
    commonSettings,
  )

lazy val abParser = (project in file("ab_parser"))
  .settings(
    commonSettings,
  )
  .dependsOn(abData % "test->test;compile->compile" )


lazy val abBlackboard = (project in file("ab_blackboard"))
  .settings(
    commonSettings,
  )
  .dependsOn(abData % "test->test;compile->compile",
             abParser % "test->test;compile->compile" )


lazy val abScene = (project in file("ab_scene"))
  .settings(
    commonSettings,
  )
  .dependsOn(abData % "test->test;compile->compile" )


lazy val abSimulators = (project in file("ab_simulators"))
  .settings(
    commonSettings,
  )
  .dependsOn(abData % "test->test;compile->compile",
             abBlackboard % "test->test;compile->compile",
	     abScene % "test->test;compile->compile" )

lazy val abWindowAgents = (project in file("ab_window_agents"))
  .settings(
    commonSettings,
  )
  .dependsOn(abData % "test->test;compile->compile",
	     abParser % "test->test;compile->compile",
             abBlackboard % "test->test;compile->compile",
	     abScene % "test->test;compile->compile",
     	     abSimulators % "test->test;compile->compile" )

lazy val root = (project in file("."))
  .aggregate(abData,abParser,abBlackboard,abScene,abSimulators,abWindowAgents)

// comment to see the different classes

// set the main class for 'sbt run'
// mainClass in (Compile, run) := Some("InteractiveBlackboard")
mainClass in (Compile, run) := Some("ab_window_agents.InteractiveBlackboard")

// set the main class for packaging the main jar
mainClass in (Compile, packageBin) := Some("ab_window_agents.InteractiveBlackboard")

// `sbt assembly` skips running the test suite first (by default it wouldn't package
// the jar at all if any test fails). To re-enable tests as part of assembly, comment
// out (or delete) the line below 
assembly / test := {}