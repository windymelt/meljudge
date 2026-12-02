package dev.capslock.meljudge.cli

import cats.syntax.all.*
import com.monovore.decline.{Command, Opts}

/** What the command line asks for. */
private[cli] enum Invocation:
  case Help
  case Version

  /** `terminal` reports that a terminal flag was present, so the error is
    * reported to a terminal rather than as a hook decision.
    */
  case Invalid(message: String, terminal: Boolean)
  case Hook(config: Option[String])
  case Plain(config: Option[String], command: Option[String])
  case Check(config: Option[String])

private[cli] object Arguments:

  private val command: Command[Invocation] =
    val config = Opts
      .option[String]("config", metavar = "PATH", help = "Rule file. Default: $XDG_CONFIG_HOME/meljudge/meljudge.conf, else ~/.config/meljudge/meljudge.conf.")
      .orNone
    val version = Opts.flag("version", help = "Print the version and exit.").orFalse
    val plain = Opts
      .flag("plain", help = "Judge CMD (or standard input when CMD is omitted or -) and print the decision with the rule adopted for each command. Exit 0 allow, 1 ask, 2 deny, 3 delegate.")
      .orFalse
    val check = Opts.flag("check", help = "Load the rule file and report errors. Exit 0 ok, 65 error.").orFalse
    val cmd = Opts.arguments[String]("CMD").orNone
    val args = (config, version, plain, check, cmd).tupled.mapValidated {
      case (_, _, true, true, _) => "--plain and --check cannot be combined".invalidNel
      case (_, _, false, _, Some(rest)) => s"unexpected argument: ${rest.head}".invalidNel
      case (_, true, _, _, _)           => Invocation.Version.validNel
      case (c, false, true, false, rest) => Invocation.Plain(c, rest.map(_.toList.mkString(" ")).filter(_ != "-")).validNel
      case (c, false, false, true, _)    => Invocation.Check(c).validNel
      case (c, false, false, false, _)   => Invocation.Hook(c).validNel
    }
    Command("meljudge", "PreToolUse hook for Claude Code. Without --plain or --check, reads a hook payload on standard input. See docs/rules.md for the rule language.")(args)

  def parse(args: Seq[String]): Invocation =
    command.parse(args) match
      case Left(help) if help.errors.isEmpty => Invocation.Help
      case Left(help) =>
        // Argument errors cannot know the intended mode for sure; treat the
        // presence of a terminal flag as a terminal invocation.
        Invocation.Invalid(help.errors.mkString("; "), args.exists(a => a == "--plain" || a == "--check" || a == "--help"))
      case Right(invocation) => invocation

  def usage: String = command.showHelp + "\n"
