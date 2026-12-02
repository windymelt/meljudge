package dev.capslock.meljudge.judge

import dev.capslock.meljudge.rule.*
import dev.capslock.meljudge.shell.SimpleCommand

/** The decision for a whole command line. See docs/rules.md, "Line
  * decision".
  */
enum Decision:
  case Allow, Deny, Ask, Delegate

/** How a command line was decided. `Deny` and `Ask` carry the command that
  * decided the line and the rule adopted for it: the first command whose rule
  * is a block rule, or an ask rule, respectively.
  */
enum Outcome:
  case Allow
  case Deny(command: SimpleCommand, rule: Rule)
  case Ask(command: SimpleCommand, rule: Rule)
  case Delegate

/** The verdict of one simple command: the last matching rule, if any. */
final case class CommandVerdict(command: SimpleCommand, rule: Option[Rule])

/** One entry produced by a rule carrying `log`. */
final case class LogEntry(command: SimpleCommand, rule: Rule)

final case class Verdict private[judge] (outcome: Outcome, commands: Vector[CommandVerdict]):
  def decision: Decision =
    outcome match
      case Outcome.Allow      => Decision.Allow
      case Outcome.Deny(_, _) => Decision.Deny
      case Outcome.Ask(_, _)  => Decision.Ask
      case Outcome.Delegate   => Decision.Delegate

  def logs: Vector[LogEntry] =
    commands.collect { case CommandVerdict(c, Some(r)) if r.log => LogEntry(c, r) }

/** Evaluates a [[RuleSet]] against the simple commands of one command line.
  * The semantics are specified in docs/rules.md.
  */
object Judge:

  def judge(rules: RuleSet, commands: Vector[SimpleCommand]): Verdict =
    val evaluated = commands.filter(_.words.nonEmpty)
    val verdicts = evaluated.map(c => CommandVerdict(c, lastMatch(rules, c)))

    def firstAdopting(action: Action): Option[(SimpleCommand, Rule)] =
      verdicts.collectFirst { case CommandVerdict(c, Some(r)) if r.action == action => (c, r) }

    val outcome =
      firstAdopting(Action.Block).map(Outcome.Deny(_, _))
        .orElse(firstAdopting(Action.Ask).map(Outcome.Ask(_, _)))
        .getOrElse(
          if verdicts.nonEmpty && verdicts.forall(_.rule.exists(_.action == Action.Pass)) then Outcome.Allow
          else Outcome.Delegate,
        )

    Verdict(outcome, verdicts)

  /** The last rule that matches `cmd`, if any. */
  private def lastMatch(rules: RuleSet, cmd: SimpleCommand): Option[Rule] =
    rules.rules.foldLeft(Option.empty[Rule]) { (acc, r) =>
      if matches(r, cmd) then Some(r) else acc
    }

  private def matches(rule: Rule, cmd: SimpleCommand): Boolean =
    rule.conditions.forall {
      case Condition.All          => true
      case Condition.Prefix(pats) => pats.exists(matchesPattern(rule.action, _, cmd))
      case Condition.Has(pats)    => pats.exists(matchesAnywhere(_, cmd))
      case Condition.Exact(pats)  =>
        pats.exists(p => p.words.size == cmd.words.size && matchesPattern(rule.action, p, cmd))
    }

  /** `has`: the pattern equals a contiguous run of literal argv words at some
    * offset. argv[0] gets no special treatment.
    */
  private def matchesAnywhere(pat: Pattern, cmd: SimpleCommand): Boolean =
    val n = pat.words.size
    (0 to cmd.words.size - n).exists { i =>
      val window = cmd.words.slice(i, i + n)
      window.forall(_.literal) && window.map(_.text) == pat.words
    }

  private def matchesPattern(action: Action, pat: Pattern, cmd: SimpleCommand): Boolean =
    val n = pat.words.size
    cmd.words.size >= n && {
      val prefix = cmd.words.take(n)
      prefix.forall(_.literal)
        && commandNameMatches(action, pat.words.head, prefix.head.text)
        && pat.words.tail.zip(prefix.tail).forall((p, w) => p == w.text)
    }

  /** `block` and `ask` match the basename of argv[0] so that a path cannot
    * dodge them; `pass` and `delegate` require a bare command name so that a
    * path cannot impersonate a permitted command.
    */
  private def commandNameMatches(action: Action, patWord: String, argv0: String): Boolean =
    action match
      case Action.Block | Action.Ask     => basename(argv0) == patWord
      case Action.Pass | Action.Delegate => argv0 == patWord

  private def basename(path: String): String =
    path.substring(path.lastIndexOf('/') + 1)
