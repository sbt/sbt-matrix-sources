lazy val check = taskKey[Unit]("")
lazy val expected = settingKey[Map[String, Set[String]]]("")

// the names right under each tree's src/<conf>, as a row reads them
def namesByTree(conf: String) = Def.task {
  val base = projectMatrixBaseDirectory.value.getAbsoluteFile
  val dirs = (Compile / unmanagedSourceDirectories).value ++
    (Test / unmanagedSourceDirectories).value
  dirs.map(_.getAbsoluteFile).filter(_.getParentFile.getName == conf)
    .filter(_.getParentFile.getParentFile.getParentFile.getParentFile == base)
    .groupBy(_.getParentFile.getParentFile.getParentFile.getName)
    .map { case (tree, ds) => tree -> ds.map(_.getName).toSet }
}

def checkRow = check := Def.uncached {
  val main = namesByTree("main").value
  val test = namesByTree("test").value
  assert(main == expected.value, s"main: $main")
  assert(test == expected.value, s"test: $test")
}

def trees(names: Set[String], platform: String, others: String*) =
  (platform +: "shared" +: others).map(t => t -> names).toMap
    .updated(platform, names + "java")

val scala212 = Set("scala-2.12.21", "scala-2.12", "scala-2", "scala")

// three platforms, so a JVM row also reads the js-jvm and jvm-native groups
lazy val multi = (projectMatrix in file("multi"))
  .customRow(true, Seq(VirtualAxis.jvm, VirtualAxis.scalaABIVersion("2.12.21")), _.settings(
    expected := trees(scala212, "jvm", "js-jvm", "jvm-native"),
    checkRow,
  ))
  // without crossPaths, a row does not read a version directory
  .customRow(true, Seq(VirtualAxis.jvm, VirtualAxis.scalaABIVersion("2.13.18")), _.settings(
    crossPaths := false,
    name := "multi-no-cross-paths",
    expected := trees(Set("scala"), "jvm", "js-jvm", "jvm-native"),
    checkRow,
  ))
  // a Java-only row does not have a Scala axis
  .customRow(false, Seq(VirtualAxis.jvm), _.settings(
    expected := trees(Set("scala"), "jvm", "js-jvm", "jvm-native"),
    checkRow,
  ))
  // stub axes, so sbt does not enable the js and native plugins
  .customRow(
    true,
    Seq("3.9.0"),
    Seq(VirtualAxis.PlatformAxis("js", "JS", "js-stub")),
    _.settings(platform := "sjs1"),
  )
  .customRow(
    true,
    Seq("3.9.0"),
    Seq(VirtualAxis.PlatformAxis("native", "Native", "native-stub")),
    _.settings(platform := "native0.5"),
  )

// one platform, so no group
lazy val single = (projectMatrix in file("single"))
  .customRow(true, Seq(VirtualAxis.jvm, VirtualAxis.scalaABIVersion("2.12.21")), _.settings(
    expected := trees(scala212, "jvm"),
    checkRow,
  ))
