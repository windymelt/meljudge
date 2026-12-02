package dev.capslock.meljudge.shell

import java.io.IOException
import java.nio.charset.StandardCharsets

/** Parses a whole shell command line and extracts every simple command that
  * may be executed, including commands buried in command/process
  * substitutions. Backed by `shfmt --tojson`, which serializes the mvdan/sh
  * AST as JSON.
  */
final class ShfmtCommandParser(shfmtPath: String = "shfmt"):

  def parse(source: String): Either[ParseError, Vector[SimpleCommand]] =
    runShfmt(source).flatMap(ShfmtAst.commands)

  private def runShfmt(source: String): Either[ParseError, String] =
    try
      val proc =
        new ProcessBuilder(shfmtPath, "--tojson", "-ln", "bash").start()
      val stdin = proc.getOutputStream
      stdin.write(source.getBytes(StandardCharsets.UTF_8))
      stdin.close()
      val out = new String(proc.getInputStream.readAllBytes(), StandardCharsets.UTF_8)
      val err = new String(proc.getErrorStream.readAllBytes(), StandardCharsets.UTF_8)
      val code = proc.waitFor()
      if code == 0 then Right(out)
      else Left(ParseError.Unparseable(err.trim))
    catch
      case e: IOException =>
        Left(ParseError.ParserFailure(s"failed to run $shfmtPath: ${e.getMessage}"))
      case e: InterruptedException =>
        Left(ParseError.ParserFailure(s"interrupted while running $shfmtPath"))
