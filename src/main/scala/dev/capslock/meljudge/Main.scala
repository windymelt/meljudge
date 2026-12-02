package dev.capslock.meljudge

import java.io.{ByteArrayOutputStream, InputStream}
import java.nio.charset.StandardCharsets

import dev.capslock.meljudge.cli.Cli

/** Entry point. Connects the process's standard input, arguments,
  * environment, and clock to [[Cli.run]].
  */
object Main:
  def main(args: Array[String]): Unit =
    val out = Cli.run(
      () => readAll(System.in),
      args.toSeq,
      sys.env,
      clock = System.currentTimeMillis,
      notice = s => { System.err.print(s); System.err.flush() },
    )
    print(out.stdout)
    System.err.print(out.stderr)
    System.out.flush()
    System.err.flush()
    sys.exit(out.exitCode)

  /** Reads until the first end of input, so that a single Ctrl-D ends input
    * from a terminal.
    */
  private def readAll(in: InputStream): String =
    val buf = new Array[Byte](8192)
    val out = new ByteArrayOutputStream()
    var n = in.read(buf)
    while n != -1 do
      out.write(buf, 0, n)
      n = in.read(buf)
    out.toString(StandardCharsets.UTF_8)
