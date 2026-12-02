package dev.capslock.meljudge.cli

/** Implements the Claude Code PreToolUse hook protocol by default, plus
  * `--plain` and `--check` for use from a terminal. See docs/rules.md, "Hook
  * protocol" and "Command line".
  */
object Cli:
  private val version = "0.0.1"

  /** `stdin` is read only when the mode needs it (hook mode, or `--plain`
    * without CMD), and only after the arguments have been parsed, so that an
    * argument error never blocks on a terminal. `notice` writes to standard
    * error immediately, before a possibly blocking read, unlike
    * [[Output.stderr]] which is written at the end.
    */
  def run(
      stdin: () => String,
      args: Seq[String],
      env: Map[String, String],
      clock: () => Long,
      notice: String => Unit = _ => (),
  ): Output =
    Arguments.parse(args) match
      case Invocation.Invalid(msg, true)    => Terminal.cliError(64, s"invalid arguments: $msg\nTry 'meljudge --help'.")
      case Invocation.Invalid(msg, false)   => HookProtocol.ask(s"invalid arguments: $msg")
      case Invocation.Help                  => Output(stdout = Arguments.usage)
      case Invocation.Version               => Output(stdout = s"meljudge version $version\n")
      case Invocation.Hook(cfg)             => HookMode.run(stdin(), cfg, env, clock)
      case Invocation.Plain(cfg, Some(cmd)) => PlainMode.run(cmd, cfg, env)
      case Invocation.Plain(cfg, None) =>
        notice("meljudge: CMD is empty; reading the command line from standard input\n")
        PlainMode.run(stdin().stripSuffix("\n"), cfg, env)
      case Invocation.Check(cfg) => CheckMode.run(cfg, env)
