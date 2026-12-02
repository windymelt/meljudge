package dev.capslock.meljudge.report

private[report] object UtcTimestamp:

  /** Formats epoch milliseconds as an ISO 8601 UTC timestamp with second
    * precision. Implemented by hand because Scala Native's javalib does not
    * provide java.time.
    */
  def format(millis: Long): String =
    val secs = Math.floorDiv(millis, 1000L)
    val days = Math.floorDiv(secs, 86400L)
    val sod = Math.floorMod(secs, 86400L)
    // Civil-from-days (Howard Hinnant's algorithm).
    val z = days + 719468
    val era = Math.floorDiv(z, 146097L)
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if mp < 10 then mp + 3 else mp - 9
    val year = if m <= 2 then y + 1 else y
    f"$year%04d-$m%02d-$d%02d" + f"T${sod / 3600}%02d:${sod % 3600 / 60}%02d:${sod % 60}%02dZ"
