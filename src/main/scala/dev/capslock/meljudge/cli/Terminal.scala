package dev.capslock.meljudge.cli

import dev.capslock.meljudge.rulefile.Loaded

/** Messages that the terminal modes write to standard error. */
private[cli] object Terminal:
  def cliError(code: Int, msg: String): Output =
    Output(stderr = s"meljudge: $msg\n", exitCode = code)

  def createdNotice(loaded: Loaded): String =
    if loaded.created then s"meljudge: no rule file was found; created a default one at ${loaded.path}\n" else ""
