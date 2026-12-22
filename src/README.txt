To execute Anemone, please

```java -jar Anemone.jar```


or

- install sbt and compile: ```sbt compile``` or ```sbt clean compile```
- execute make assembly: ```sbt assembly```
- then run: ```java -jar target/scala-2.12/root-assembly-0.1.0-SNAPSHOT.jar```
- test```sbt test```

Note: `sbt assembly` does NOT run the test suite first (see `assembly / test := {}`
in build.sbt), otherwise a single failing test would block packaging the jar.
To re-enable running the tests as part of `sbt assembly`, comment out or delete
that line in build.sbt. You can always run the tests on their own with `sbt test`.
