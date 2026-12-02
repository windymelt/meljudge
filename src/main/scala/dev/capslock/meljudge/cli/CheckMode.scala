package dev.capslock.meljudge.cli

import dev.capslock.meljudge.rulefile.RuleFile

/** Loads the rule file and reports errors. See docs/rules.md, "Check mode". */
private[cli] object CheckMode:

  def run(configFlag: Option[String], env: Map[String, String]): Output =
    RuleFile.load(configFlag, env) match
      case Left(msg) => Terminal.cliError(65, msg)
      case Right(loaded) =>
        Output(stdout = s"ok: ${loaded.path} (${loaded.rules.rules.size} rules)\n", stderr = Terminal.createdNotice(loaded))
