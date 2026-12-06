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

lazy val checkResources = taskKey[Unit]("")

// resources stay under every tree the row reads, whatever its Scala directories
def checkRowResources = checkResources := Def.uncached {
  val base = projectMatrixBaseDirectory.value.getAbsoluteFile
  val dirs = (Compile / unmanagedResourceDirectories).value ++
    (Test / unmanagedResourceDirectories).value
  val got = dirs.map(_.getAbsoluteFile)
    .filter(_.getParentFile.getParentFile.getParentFile.getParentFile == base).toSet
  val want = for {
    tree <- expected.value.keySet
    conf <- Set("main", "test")
  } yield base / tree / "src" / conf / "resources"
  assert(got == want, s"resources: $got")
}

val scala213 = Set("scala-2.13.18", "scala-2.13", "scala-2", "scala")

// a build adds a range directory to the 2.12 rows of a matrix
lazy val ranged = (projectMatrix in file("ranged"))
  .settings(
    projectMatrixSourcesScalaSuffixes ++= {
      if (scalaBinaryVersion.value == "2.12") Seq("pre-2.13") else Nil
    },
  )
  .customRow(true, Seq(VirtualAxis.jvm, VirtualAxis.scalaABIVersion("2.12.21")), _.settings(
    expected := trees(scala212 + "scala-pre-2.13", "jvm", "js-jvm", "jvm-native"),
    checkRow,
    checkRowResources,
  ))
  .customRow(true, Seq(VirtualAxis.jvm, VirtualAxis.scalaABIVersion("2.13.18")), _.settings(
    expected := trees(scala213, "jvm", "js-jvm", "jvm-native"),
    checkRow,
  ))
  .customRow(
    true,
    Seq("3.9.0"),
    Seq(VirtualAxis.PlatformAxis("js", "JS", "js-stub")),
    _.settings(platform := "sjs1"),
  )
  // without crossPaths, a row still reads what the build adds
  .customRow(
    true,
    Seq("2.12.21"),
    Seq(VirtualAxis.PlatformAxis("js", "JS", "js-stub")),
    _.settings(
      platform := "sjs1",
      crossPaths := false,
      name := "ranged-no-cross-paths",
      expected := trees(Set("scala-pre-2.13", "scala"), "js", "js-jvm", "js-native"),
      checkRow,
      checkRowResources,
    ),
  )
  .customRow(
    true,
    Seq("3.9.0"),
    Seq(VirtualAxis.PlatformAxis("native", "Native", "native-stub")),
    _.settings(platform := "native0.5"),
  )

// a row replaces its list
lazy val replaced = (projectMatrix in file("replaced"))
  .customRow(true, Seq(VirtualAxis.jvm, VirtualAxis.scalaABIVersion("2.13.18")), _.settings(
    projectMatrixSourcesScalaSuffixes := Seq("2.13+"),
    expected := trees(Set("scala", "scala-2.13+"), "jvm"),
    checkRow,
    checkRowResources,
  ))
  .customRow(true, Seq(VirtualAxis.jvm, VirtualAxis.scalaABIVersion("2.12.21")), _.settings(
    expected := trees(scala212, "jvm"),
    checkRow,
  ))

// a row removes one suffix
lazy val removed = (projectMatrix in file("removed"))
  .customRow(true, Seq(VirtualAxis.jvm, VirtualAxis.scalaABIVersion("2.12.21")), _.settings(
    projectMatrixSourcesScalaSuffixes -= "2",
    expected := trees(scala212 - "scala-2", "jvm"),
    checkRow,
    checkRowResources,
  ))
