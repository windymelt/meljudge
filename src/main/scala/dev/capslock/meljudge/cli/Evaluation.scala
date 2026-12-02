package dev.capslock.meljudge.cli

import dev.capslock.meljudge.judge.{Judge, Verdict}
import dev.capslock.meljudge.rulefile.{Loaded, RuleFile}
import dev.capslock.meljudge.shell.{ParseError, ShfmtCommandParser}

/** Loads the rule file, parses a command line, and judges it. Shared by hook
  * and plain modes.
  */
private[cli] object Evaluation:

  enum Failure:
    case RuleFile(message: String)
    case Unparseable(message: String)
    case Backend(message: String)

  def evaluate(
      commandLine: String,
      configFlag: Option[String],
      env: Map[String, String],
  ): Either[Failure, (Loaded, Verdict)] =
    for
      loaded <- RuleFile.load(configFlag, env).left.map(Failure.RuleFile(_))
      rules = loaded.rules
      cmds <- ShfmtCommandParser(rules.settings.shfmt.getOrElse("shfmt")).parse(commandLine).left.map {
        case ParseError.Unparseable(msg)   => Failure.Unparseable(msg)
        case ParseError.ParserFailure(msg) => Failure.Backend(msg)
      }
    yield (loaded, Judge.judge(rules, cmds))
