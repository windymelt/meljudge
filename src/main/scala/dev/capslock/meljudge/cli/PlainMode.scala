package dev.capslock.meljudge.cli

import dev.capslock.meljudge.cli.Evaluation.Failure
import dev.capslock.meljudge.judge.Decision
import dev.capslock.meljudge.report.Report

/** Judges a command line given on the command line or standard input. See
  * docs/rules.md, "Plain mode".
  */
private[cli] object PlainMode:

  def run(commandLine: String, configFlag: Option[String], env: Map[String, String]): Output =
    Evaluation.evaluate(commandLine, configFlag, env) match
      case Left(Failure.RuleFile(msg))    => Terminal.cliError(65, msg)
      case Left(Failure.Unparseable(msg)) => Terminal.cliError(65, s"cannot parse command line: $msg")
      case Left(Failure.Backend(msg))     => Terminal.cliError(69, s"parser failure: $msg")
      case Right((loaded, verdict)) =>
        val (name, reason) = Report.summary(verdict)
        val table = Report.table(verdict)
        val code = verdict.decision match
          case Decision.Allow    => 0
          case Decision.Ask      => 1
          case Decision.Deny     => 2
          case Decision.Delegate => 3
        Output(stdout = s"$name: $reason\n$table", stderr = Terminal.createdNotice(loaded), exitCode = code)
