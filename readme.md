# sbt-matrix-sources

Makes migration to `projectMatrix` in sbt 2 from
[`crossProject`](https://github.com/portable-scala/sbt-crossproject) a little easier:
adds its source layout, and an ability to add a
row for each platform and Scala version in one call.

The plugin supports only one layout today, the one that is compatible with what
[`sbt-crossproject`](https://github.com/portable-scala/sbt-crossproject) defines.
If you move a build from [`crossProject`](https://github.com/portable-scala/sbt-crossproject) to `projectMatrix`,
this plugin will allow every source file to remain where it is.

The plugin only adds directories (as described below), it doesn't remove any that are
defined by `projectMatrix` or the user.

Every row of a matrix gets `<platform_part>/src/main/<language_part>` (with the same under
`src/test`), where:

- `<platform_part>` is one of:
  - `shared`: covers all platforms
  - each configured platform axis, such as `jvm`, `js` or `native`
  - each sorted partial sub-group of platforms, such as `js-jvm`
- `<language_part>` is one of:
  - `scala`
  - `scala-<version_prefix>`, one for each prefix of the row's Scala version
    - e.g., for `scala-2.13.18`, includes the version plus `scala-2.13` and `scala-2`
    - see also how to [customize scala dirs](#changing-the-scala-directories)
  - `java` (only under the row's own platform)
  - `resources`

## Usage

```scala
addSbtPlugin("com.github.sbt" % "sbt-matrix-sources" % "<version>")
```

```scala
lazy val core = (projectMatrix in file("core"))
  .jvmPlatform(scalaVersions = Seq("2.13.18", "3.9.0"))
  .jsPlatform(scalaVersions = Seq("3.9.0"))
```

For the JVM row, the plugin adds these directories under `core/`:

| directory | what to put in it |
|---|---|
| `jvm/src/main/java` | platform, Java |
| `jvm/src/main/{scala*,resources}` | platform, resources, Scala and all prefix versions |
| `shared/src/main/{scala*,resources}` | all platforms, resources and Scala (with versions) |

Note that with only two platforms `shared` covers both, and there are no partial
cross-platform subgroups. If we also use `.nativePlatform(scalaVersions = Seq("3.9.0"))`,
it adds one directory for each pair, so for JVM it would include:

| directory | what to put in it |
|---|---|
| `js-jvm/src/main/{scala*,resources}` | JS and JVM rows (subdirs, as above) |
| `jvm-native/src/main/{scala*,resources}` | JVM and Native rows (subdirs, as above) |

## Adding rows

Import the calls below at the top of `build.sbt`:

```scala
import sbtmatrixsources.ProjectMatrixRows.*
```

[`crossProject`](https://github.com/portable-scala/sbt-crossproject) allows adding
multiple platforms and scala versions easily. To achieve the same with `projectMatrix`,
use one of the `addPlatforms` overloads:

```scala
// crossProject syntax
lazy val coreCrossProject = crossProject(JVMPlatform, JSPlatform).in(file("core"))
  .settings(
    crossScalaVersions := Seq("2.13.18", "3.9.0"),
    scalacOptions += "-deprecation",
  )

// projectMatrix syntax
lazy val coreProjectMatrix = (projectMatrix in file("core"))
  .addPlatforms(VirtualAxis.jvm, VirtualAxis.js)("2.13.18", "3.9.0")(
    _.settings(scalacOptions += "-deprecation")
  )
```

`addPlatforms` adds four rows, one per platform and version. The first group takes the platforms,
the second the Scala versions, the third a `Project => Project` function that sets up each row.

Without a `CrossVersion`, a version is binary: the row for `2.13.18` is `coreProjectMatrix2_13`,
and it publishes as `coreProjectMatrix_2.13`, since `crossVersion` keeps its default. A compiler
plugin has to publish under the full version. Provide the cross version with the versions, and
sbt sets `crossVersion` on each row, so the row id and the artifact suffix agree. The function
group is optional:

```scala
lazy val plugin = (projectMatrix in file("plugin"))
  .addPlatforms(VirtualAxis.jvm)(CrossVersion.full, "2.13.18")
```

This adds the row `plugin2_13_18`, which publishes as `plugin_2.13.18`.

The axis value is what the row id carries: `2_13` above is the value `2.13`. `CrossVersionAxes`
builds axes with other values. `CrossVersionAxes.partial("3.3.6")` has the value `3.3`, for a row
`core3_3`; `CrossVersionAxes.full("2.13.18")` has `2.13.18`; `CrossVersionAxes.by(f)(versions*)`
has whatever `f` returns. These set no `crossVersion`. To set one, pass it first, as in
`CrossVersionAxes.partial(CrossVersion.binary, "3.3.6")`. `CrossVersionAxes()` with no version
adds one row per platform without a Scala library, for Java-only code.

A build can define axes of its own, for anything that is neither a platform nor a Scala version.
An axis is a `VirtualAxis.WeakAxis` with an id suffix and a directory suffix. Add such axes after
the versions, and put what the axis stands for in the settings of its rows:

```scala
// project/SparkAxis.scala
case class SparkAxis(idSuffix: String, directorySuffix: String) extends VirtualAxis.WeakAxis

// build.sbt
lazy val spark = SparkAxis("Spark", "-spark")

lazy val core = (projectMatrix in file("core"))
  .addPlatforms(VirtualAxis.jvm)("2.13.18")(spark)(
    _.settings(libraryDependencies += "org.apache.spark" %% "spark-sql" % "3.5.1")
  )
```

This adds the row `coreSpark2_13`. The id suffix follows the platform's and precedes the
version's.

In [`crossProject`](https://github.com/portable-scala/sbt-crossproject), `jvmSettings` takes
the settings of one platform. If the settings differ between platforms or versions, use
`addPlatformsBy` instead: the function takes the platform and the version axis of each row. To
vary the versions by platform, pass a function of the platform instead of the versions:

```scala
lazy val wasm = VirtualAxis.PlatformAxis("wasm", "Wasm", "wasm")

lazy val lib = (projectMatrix in file("lib"))
  .addPlatformsBy(VirtualAxis.jvm, wasm)(
    p => if (p == wasm) Seq("2.13.18") else Seq("2.13.18", "3.9.0")
  )((p, v) => _.settings(platform := p.value, name := s"lib-${v.scalaVersion}"))
```

No platform axis sets `platform`. Every row starts at `jvm`, and the Scala.js and Scala Native
plugins set theirs. sbt names a row's output directory from `platform`, the Scala version and the
module name, so the wasm row and the jvm row of one Scala version get the same directory, and sbt
refuses to load the build. Set `platform` on the rows of a custom platform, as the `lib` example
does with `platform := p.value`.

## Changing the Scala directories

The setting `projectMatrixSourcesScalaSuffixes` can be used to modify which source directories
are used for different scala versions (defaults are described above).

To add `scala-pre-2.13` to the 2.12 rows of a matrix:

```scala
lazy val munit = (projectMatrix in file("munit"))
  .settings(
    projectMatrixSourcesScalaSuffixes ++= { // add to the default
      if (scalaBinaryVersion.value == "2.12") Seq("pre-2.13") else Nil
    },
  )
```

We can also replace the whole set of suffixes, here for one row through `addPlatformsBy` (see
[Adding rows](#adding-rows)); the row still reads `scala`:

```scala
lazy val core = (projectMatrix in file("core"))
  .addPlatformsBy(VirtualAxis.jvm)("2.13.18")((_, _) => // override the default
    _.settings(projectMatrixSourcesScalaSuffixes := Seq("2.13+")),
  )
```

Similarly, to remove an entry: `projectMatrixSourcesScalaSuffixes -= "2"`.

## Requirements

sbt 2.1.0 or later, where `ProjectMatrix` is part of sbt itself. In an sbt 1 build,
`sbt-projectmatrix` provides `projectMatrix`, and this plugin does not support that.
