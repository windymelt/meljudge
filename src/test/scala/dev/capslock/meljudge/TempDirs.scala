package dev.capslock.meljudge

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path}

import scala.util.Using

/** Gives each test that uses `tmp` a fresh temporary directory, deleted with
  * everything under it after the test.
  */
trait TempDirs extends munit.FunSuite:
  protected val tmp: FunFixture[Path] = FunFixture[Path](
    setup = _ => Files.createTempDirectory("meljudge-test"),
    teardown = TempDirs.deleteTree,
  )

  protected def write(dir: Path, name: String, content: String): Path =
    val p = dir.resolve(name)
    Files.write(p, content.getBytes(StandardCharsets.UTF_8))
    p

  protected def read(p: Path): String = new String(Files.readAllBytes(p), StandardCharsets.UTF_8)

object TempDirs:
  private def deleteTree(p: Path): Unit =
    if Files.isDirectory(p) then Using.resource(Files.list(p))(_.forEach(deleteTree))
    Files.delete(p)
