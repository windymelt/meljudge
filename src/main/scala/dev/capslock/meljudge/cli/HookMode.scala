package dev.capslock.meljudge.cli

import dev.capslock.meljudge.cli.Evaluation.Failure
import dev.capslock.meljudge.judge.{Decision, Verdict}
import dev.capslock.meljudge.report.Report
import dev.capslock.meljudge.rulefile.Loaded

/** Decides a PreToolUse hook payload. See docs/rules.md, "Hook mode". */
private[cli] object HookMode:

  def run(stdin: String, configFlag: Option[String], env: Map[String, String], clock: () => Long): Output =
    HookProtocol.decode(stdin) match
      case Left(msg)   => HookProtocol.ask(s"failed to decode hook input: $msg")
      case Right(None) => Output()
      case Right(Some(commandLine)) =>
        Evaluation.evaluate(commandLine, configFlag, env) match
          case Left(Failure.RuleFile(msg))    => HookProtocol.ask(msg)
          case Left(Failure.Backend(msg))     => HookProtocol.ask(s"parser failure: $msg")
          case Left(Failure.Unparseable(msg)) => Output(stderr = s"meljudge: cannot parse command line: $msg\n")
          case Right((Loaded(path, _, true), _)) =>
            HookProtocol.ask(s"no rule file was found, so a default one that delegates everything was created at $path; edit it to add rules")
          case Right((Loaded(_, rules, false), verdict)) =>
            LogFile.write(rules.settings.log, Report.logLines(verdict, clock)) match
              case Left(err) => HookProtocol.ask(s"cannot write log: $err")
              case Right(stderr) =>
                val out = emit(verdict)
                out.copy(stderr = stderr + out.stderr)

  private def emit(verdict: Verdict): Output =
    verdict.decision match
      case Decision.Delegate => Output()
      case _ =>
        val (name, reason) = Report.summary(verdict)
        HookProtocol.decision(name, reason)
