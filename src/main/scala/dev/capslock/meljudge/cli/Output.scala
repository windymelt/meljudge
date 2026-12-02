package dev.capslock.meljudge.cli

/** What one invocation writes and how it exits. In hook mode `exitCode` is
  * always 0 and `stdout` is empty when the decision is delegated.
  */
final case class Output(stdout: String = "", stderr: String = "", exitCode: Int = 0)
