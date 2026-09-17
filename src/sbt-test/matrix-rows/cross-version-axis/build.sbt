import sbtmatrixsources.ProjectMatrixRows.*

lazy val check = taskKey[Unit]("")

// a version on its own is the binary axis
lazy val bin = (projectMatrix in file("bin"))
  .addPlatforms(VirtualAxis.jvm)("2.13.18")(
    _.settings(check := assert(crossVersion.value != CrossVersion.full, "bin"))
  )

// with CrossVersion.full, the axis holds the whole version, and the row sets crossVersion
lazy val full = (projectMatrix in file("full"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersion.full, "2.13.18")(
    _.settings(check := assert(crossVersion.value == CrossVersion.full, "full"))
  )

// the axis value is the version in the artifact name under the cross version
lazy val patch = (projectMatrix in file("patch"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersion.patch, "2.13.18")

lazy val fixed = (projectMatrix in file("fixed"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersion.constant("foo").axes("2.13.18"))

// the axis value leaves out the prefix and the suffix of the artifact name
lazy val wrapped = (projectMatrix in file("wrapped"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersion.binaryWith("pre_", "_post"), "2.13.18")

// the build's own axis leaves crossVersion at its default
lazy val part = (projectMatrix in file("part"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersionAxes(VirtualAxis.scalaPartialVersion("2.13.18")))

// versions alone become binary axes; the 3.3.6 row has no suffix, as 3.x is the default
lazy val one = (projectMatrix in file("one")).addPlatforms(VirtualAxis.jvm)("2.13.18")
lazy val many = (projectMatrix in file("many"))
  .addPlatforms(VirtualAxis.jvm)("2.13.18", "3.3.6")

// the build's own axes
lazy val mixed = (projectMatrix in file("mixed")).addPlatforms(VirtualAxis.jvm)(
  VirtualAxis.scalaABIVersion("2.13.18"), VirtualAxis.scalaPartialVersion("3.3.6")
)

// each factory sets the axis value of its rows
lazy val abi = (projectMatrix in file("abi"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersionAxes.abi("2.13.18"))
lazy val partial = (projectMatrix in file("partial"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersionAxes.partial("3.3.6"))
lazy val whole = (projectMatrix in file("whole"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersionAxes.full("2.13.18"))
lazy val byValue = (projectMatrix in file("byValue"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersionAxes.by(_.take(1))("2.13.18"))

// the same factories with a cross version; each row sets crossVersion to it
lazy val byCv = (projectMatrix in file("byCv"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersion.full.axesBy(_.take(1))("2.13.18"))(
    _.settings(check := assert(crossVersion.value == CrossVersion.full, "byCv"))
  )
lazy val partialCv = (projectMatrix in file("partialCv"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersion.full.axesPartial("3.3.6"))(
    _.settings(check := assert(crossVersion.value == CrossVersion.full, "partialCv"))
  )
lazy val byFactory = (projectMatrix in file("byFactory"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersionAxes.by(CrossVersion.full)(_.take(1))("2.13.18"))(
    _.settings(check := assert(crossVersion.value == CrossVersion.full, "byFactory"))
  )
lazy val partialFactory = (projectMatrix in file("partialFactory"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersionAxes.partial(CrossVersion.full, "3.3.6"))(
    _.settings(check := assert(crossVersion.value == CrossVersion.full, "partialFactory"))
  )

// without a version: one row, without the Scala library
lazy val java = (projectMatrix in file("java")).addPlatforms(VirtualAxis.jvm)(
  CrossVersionAxes()
)(_.settings(check := assert(!autoScalaLibrary.value, "java")))

// a cross version without a version: one row, no Scala library, and the cross version set
lazy val javaCv = (projectMatrix in file("javaCv"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersion.full)(
    _.settings(
      check := {
        assert(!autoScalaLibrary.value, "javaCv")
        assert(crossVersion.value == CrossVersion.full, "javaCv")
      }
    )
  )

lazy val root = (project in file("."))
  .settings(
    check := {
      val matrices = Seq(bin, full, patch, fixed, wrapped, part, one, many, mixed, abi, partial,
        whole, byValue, byCv, partialCv, byFactory, partialFactory, java, javaCv)
      val ids = matrices.flatMap(_.allProjects().map(_._1.id))
      val named = Seq("bin2_13", "full2_13_18", "patch2_13_18", "fixedfoo", "wrapped2_13",
        "part2_13", "one2_13", "many2_13", "many", "mixed2_13", "mixed3_3", "abi2_13",
        "partial3_3", "whole2_13_18", "byValue2", "byCv2", "partialCv3_3", "byFactory2",
        "partialFactory3_3", "java", "javaCv")
      assert(ids == named, s"rows: $ids")
    },
  )
