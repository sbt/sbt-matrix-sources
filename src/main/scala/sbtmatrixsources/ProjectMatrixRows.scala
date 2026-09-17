/*
 * sbt-matrix-sources
 * Copyright 2026, the sbt contributors
 * Licensed under Apache License 2.0 (see LICENSE)
 */

package sbtmatrixsources

import sbt.*
import sbt.VirtualAxis.*

/**
 * Extends `ProjectMatrix` with calls that add rows for several platforms and Scala versions at
 * once. To use them, import `sbtmatrixsources.ProjectMatrixRows.*`.
 *
 * @see [[https://github.com/sbt/sbt-matrix-sources the readme]], for the calls it adds
 */
object ProjectMatrixRows:

  extension (self: ProjectMatrix)

    /** Applies `f` to this matrix once for each item in `seq`. */
    def foldOver[A](seq: Iterable[A])(f: (ProjectMatrix, A) => ProjectMatrix): ProjectMatrix = seq
      .foldLeft(self)(f)

    /**
     * Add rows to the matrix:
     *   - if `crossAxes` contains scala versions, adds a row for each platform and for each Scala
     *     version, setting [[sbt.Keys.scalaVersion]]
     *   - otherwise, adds a row for each platform, disabling both [[sbt.Keys.autoScalaLibrary]] and
     *     [[sbt.Keys.crossPaths]].
     *
     * @param crossAxes contains zero or more scala versions; if it also contains a cross version,
     *   sets [[sbt.Keys.crossVersion]] on each row.
     *
     * @param platforms contains one or more platforms to emit rows for; if no platforms are
     *   specified, no additional rows will be created.
     *
     * @param extraAxes contains additional axes; may not contain any
     *   [[sbt.VirtualAxis.PlatformAxis]] or [[sbt.VirtualAxis.ScalaVersionAxis]].
     *
     * @param transform applies a transformation to the Project when it's emitted.
     */
    def addCrossVersionPlatforms(
        crossAxes: CrossVersionAxes,
        platforms: Seq[PlatformAxis],
        extraAxes: Seq[VirtualAxis],
    )(transform: Project => Project): ProjectMatrix =
      if extraAxes.exists(_.isInstanceOf[PlatformAxis | ScalaVersionAxis]) then
        sys.error("extraAxes must not contain a PlatformAxis or ScalaVersionAxis")
      foldOver(platforms): (acc, platform) =>
        val axesWithPlatform = platform +: extraAxes
        if crossAxes.axes.isEmpty then
          acc.customRow(autoScalaLibrary = false, crossAxes.cvOpt, Nil, axesWithPlatform)(transform)
        else
          acc.foldOver(crossAxes.axes): (acc, sv) =>
            val axes = sv +: axesWithPlatform
            acc.customRow(autoScalaLibrary = true, crossAxes.cvOpt, Nil, axes)(transform)

    /**
     * Adds a row for each platform and each version; without a version, one row for each platform.
     * @see [[addCrossVersionPlatforms]].
     */
    def addPlatforms(platforms: PlatformAxis*)(crossAxes: CrossVersionAxes, extraAxes: VirtualAxis*)(
        transform: Project => Project,
    ): ProjectMatrix = addCrossVersionPlatforms(crossAxes, platforms, extraAxes)(transform)

    /**
     * Adds a row for each platform and each version; without a version, one row for each platform.
     * @param scalaVersions axes or versions (as ABI: 2.x.y to 2.x, 3.x.y to 3)
     * @see [[addCrossVersionPlatforms]].
     */
    def addPlatforms(platforms: PlatformAxis*)(
        scalaVersions: (String | ScalaVersionAxis)*,
    )(extraAxes: VirtualAxis*)(transform: Project => Project): ProjectMatrix =
      addCrossVersionPlatforms(toCrossAxes(scalaVersions), platforms, extraAxes)(transform)

    /**
     * Adds a row for each platform and each version; without a version, one row for each platform.
     * @param scalaVersions axes or versions (as ABI: 2.x.y to 2.x, 3.x.y to 3)
     * @see [[addCrossVersionPlatforms]].
     */
    def addPlatforms(
        platforms: PlatformAxis*,
    )(scalaVersions: (String | ScalaVersionAxis)*)(transform: Project => Project): ProjectMatrix =
      addCrossVersionPlatforms(toCrossAxes(scalaVersions), platforms, Nil)(transform)

    /**
     * Adds a row for each platform and each version; without a version, one row for each platform.
     * @param scalaVersions axes or versions (as ABI: 2.x.y to 2.x, 3.x.y to 3)
     * @see [[addCrossVersionPlatforms]].
     */
    def addPlatforms(platforms: PlatformAxis*)(
        scalaVersions: (String | ScalaVersionAxis)*,
    ): ProjectMatrix = addPlatforms(platforms*)(scalaVersions*)(identity[Project])

    /**
     * Adds a row for each platform and each version; without a version, one row for each platform.
     * @see [[addCrossVersionPlatforms]].
     */
    def addPlatforms(
        platforms: PlatformAxis*,
    )(crossAxes: CrossVersionAxes, extraAxes: VirtualAxis*): ProjectMatrix =
      addPlatforms(platforms*)(crossAxes, extraAxes*)(identity[Project])

    /**
     * Adds a row for each platform and each version; without a version, one row for each platform.
     * @param cv CrossVersion to use with scala versions.
     * @see [[addCrossVersionPlatforms]].
     */
    def addPlatforms(
        platforms: PlatformAxis*,
    )(cv: CrossVersion, scalaVersions: String*): ProjectMatrix =
      addPlatforms(platforms*)(cv.axes(scalaVersions*))

    /**
     * Adds a row for each platform and each version; without a version, one row for each platform.
     * @param cv CrossVersion to use with scala versions.
     * @see [[addCrossVersionPlatforms]].
     */
    def addPlatforms(platforms: PlatformAxis*)(cv: CrossVersion, scalaVersions: String*)(
        extraAxes: VirtualAxis*,
    )(transform: Project => Project): ProjectMatrix =
      addPlatforms(platforms*)(cv.axes(scalaVersions*), extraAxes*)(transform)

    /**
     * Adds a row for each platform and each version; without a version, one row for each platform.
     * @param cv CrossVersion to use with scala versions.
     * @see [[addCrossVersionPlatforms]].
     */
    def addPlatforms(platforms: PlatformAxis*)(cv: CrossVersion, scalaVersions: String*)(
        transform: Project => Project,
    ): ProjectMatrix = addPlatforms(platforms*)(cv, scalaVersions*)()(transform)

    /**
     * Adds a row for each platform and each version. Without a version, it does not add a row.
     * @see [[addCrossVersionPlatforms]]
     */
    def addPlatformsBy(
        platforms: PlatformAxis*,
    )(crossAxes: CrossVersionAxes, extraAxes: VirtualAxis*)(
        transform: (PlatformAxis, ScalaVersionAxis) => Project => Project,
    ): ProjectMatrix = foldOver(platforms): (acc, platform) =>
      acc.foldOver(crossAxes.axes): (acc, sv) =>
        val axes = new CrossVersionAxes(crossAxes.cvOpt, Seq(sv))
        acc.addCrossVersionPlatforms(axes, Seq(platform), extraAxes)(transform(platform, sv))

    /**
     * Adds a row for each platform and each version. Without a version, it does not add a row.
     * @param scalaVersions axes or versions (as ABI: 2.x.y to 2.x, 3.x.y to 3)
     * @see [[addCrossVersionPlatforms]]
     */
    def addPlatformsBy(platforms: PlatformAxis*)(scalaVersions: (String | ScalaVersionAxis)*)(
        extraAxes: VirtualAxis*,
    )(transform: (PlatformAxis, ScalaVersionAxis) => Project => Project): ProjectMatrix =
      addPlatformsBy(platforms*)(toCrossAxes(scalaVersions), extraAxes*)(transform)

    /**
     * Adds a row for each platform and each version. Without a version, it does not add a row.
     * @param scalaVersions axes or versions (as ABI: 2.x.y to 2.x, 3.x.y to 3)
     * @see [[addCrossVersionPlatforms]]
     */
    def addPlatformsBy(platforms: PlatformAxis*)(scalaVersions: (String | ScalaVersionAxis)*)(
        transform: (PlatformAxis, ScalaVersionAxis) => Project => Project,
    ): ProjectMatrix = addPlatformsBy(platforms*)(scalaVersions*)()(transform)

    /**
     * Adds a row for each platform and each version. Without a version, it does not add a row.
     * @param cv CrossVersion to use with scala versions.
     * @see [[addCrossVersionPlatforms]]
     */
    def addPlatformsBy(platforms: PlatformAxis*)(cv: CrossVersion, scalaVersions: String*)(
        transform: (PlatformAxis, ScalaVersionAxis) => Project => Project,
    ): ProjectMatrix = addPlatformsBy(platforms*)(CrossVersionAxes(cv, scalaVersions*))(transform)

    /**
     * Adds a row for each platform and each version. Without a version, it does not add a row.
     * @param scalaVersionsByPlatform returns axes or versions of a platform (as ABI: 2.x.y to 2.x,
     *   3.x.y to 3)
     * @see [[addCrossVersionPlatforms]]
     */
    def addPlatformsBy(
        platforms: PlatformAxis*,
    )(scalaVersionsByPlatform: PlatformAxis => CrossVersionAxes | Seq[String | ScalaVersionAxis])(
        transform: (PlatformAxis, ScalaVersionAxis) => Project => Project,
    ): ProjectMatrix = foldOver(platforms): (acc, platform) =>
      val crossAxes = scalaVersionsByPlatform(platform) match
        case axes: CrossVersionAxes => axes
        case versions: Seq[String | ScalaVersionAxis] => toCrossAxes(versions)
      acc.addPlatformsBy(platform)(crossAxes)(transform)

  end extension

  private def toCrossAxes(versions: Seq[String | ScalaVersionAxis]): CrossVersionAxes =
    CrossVersionAxes(versions.map {
      case version: String => scalaABIVersion(version)
      case axis: ScalaVersionAxis => axis
    }*)

  extension (cv: CrossVersion)
    /** The axis of a row that builds `scalaVersion` under this cross version. */
    def axes(scalaVersions: String*): CrossVersionAxes = CrossVersionAxes(cv, scalaVersions*)

    def axesBy(f: String => String)(scalaVersions: String*): CrossVersionAxes = CrossVersionAxes
      .by(cv)(f)(scalaVersions*)

    def axesPartial(scalaVersions: String*): CrossVersionAxes = CrossVersionAxes
      .partial(cv, scalaVersions*)
  end extension

  /**
   * The Scala versions of the rows to add:
   *   - with axes, a row for each Scala version
   *   - without one, a single row with no Scala version
   */
  final class CrossVersionAxes private[sbtmatrixsources] (
      private[sbtmatrixsources] val cvOpt: Option[CrossVersion],
      private[sbtmatrixsources] val axes: Seq[ScalaVersionAxis],
  )

  object CrossVersionAxes:

    /** Takes the build's own axes. Rows from them don't set `crossVersion`. */
    def apply(scalaVersions: ScalaVersionAxis*): CrossVersionAxes =
      new CrossVersionAxes(None, scalaVersions)

    private def getAxesBy(f: String => String)(scalaVersions: Seq[String]): Seq[ScalaVersionAxis] =
      scalaVersions.map(scalaVersionAxisBy(f))

    /** Builds an axis for each version. Each axis takes the value that `f` returns. */
    def by(f: String => String)(scalaVersions: String*): CrossVersionAxes =
      new CrossVersionAxes(None, getAxesBy(f)(scalaVersions))

    /** As `by` above. Rows built from these axes set `crossVersion` to `cv`. */
    def by(cv: CrossVersion)(f: String => String)(scalaVersions: String*): CrossVersionAxes =
      new CrossVersionAxes(Some(cv), getAxesBy(f)(scalaVersions))

    /** Builds an axis with the partial version, such as `3.3` for `3.3.6`. */
    def partial(scalaVersions: String*): CrossVersionAxes =
      by(scalaPartialVersionValue)(scalaVersions*)

    /** As `partial` above. Rows built from these axes set `crossVersion` to `cv`. */
    def partial(cv: CrossVersion, scalaVersions: String*): CrossVersionAxes =
      by(cv)(scalaPartialVersionValue)(scalaVersions*)

    /** Builds an axis with the ABI version, such as `2.13` for `2.13.18`. */
    def abi(scalaVersions: String*): CrossVersionAxes =
      by(CrossVersion.binaryScalaVersion)(scalaVersions*)

    /** Builds an axis with the whole version. */
    def full(scalaVersions: String*): CrossVersionAxes = by(identity[String])(scalaVersions*)

    /** Builds an axis with the version that sbt puts in the artifact name under `cv`. */
    def apply(cv: CrossVersion, scalaVersions: String*): CrossVersionAxes =
      val parser = CrossVersion.parser(cv)
      by(cv) { scalaVersion =>
        val binaryVersion = CrossVersion.binaryScalaVersion(scalaVersion)
        parser(scalaVersion, binaryVersion).fold(binaryVersion)((_, version, _) => version)
      }(scalaVersions*)

  end CrossVersionAxes

end ProjectMatrixRows
