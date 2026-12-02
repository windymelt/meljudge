package dev.capslock.meljudge.report

import dev.capslock.meljudge.judge.{Outcome, Verdict}
import dev.capslock.meljudge.rule.Rule
import dev.capslock.meljudge.shell.SimpleCommand

/** Renders a [[Verdict]] as text: the decision and its reason, the per-command
  * table of `--plain`, and log lines.
  */
object Report:

  /** The decision name as used in the hook protocol, and the reason. */
  def summary(verdict: Verdict): (String, String) =
    verdict.outcome match
      case Outcome.Delegate => ("delegate", "no decision; the normal permission flow applies")
      case Outcome.Deny(c, r) =>
        ("deny", withReason(r, s"\"${argv(c)}\" matches block rule at line ${r.line}"))
      case Outcome.Ask(c, r) =>
        ("ask", withReason(r, s"\"${argv(c)}\" matches ask rule at line ${r.line}"))
      case Outcome.Allow =>
        val lines = verdict.commands.flatMap(_.rule).map(_.line).distinct.sorted
        ("allow", s"every command matches a pass rule (lines ${lines.mkString(", ")})")

  /** One line per command with the rule adopted for it. */
  def table(verdict: Verdict): String =
    verdict.commands.map { cv =>
      val action = cv.rule.map(r => r.action.toString.toLowerCase + (if r.log then " log" else "")).getOrElse("-")
      val line = cv.rule.map(r => s"line ${r.line}").getOrElse("-")
      f"  $action%-10s $line%-8s ${argv(cv.command)}\n"
    }.mkString

  /** One line per log entry, stamped with the time from `clock`. Returns an
    * empty string without calling `clock` when there is nothing to log.
    */
  def logLines(verdict: Verdict, clock: () => Long): String =
    val entries = verdict.logs
    if entries.isEmpty then ""
    else
      val stamp = UtcTimestamp.format(clock())
      val dec = verdict.decision.toString.toLowerCase
      entries.map { e =>
        s"$stamp $dec rule=${e.rule.line} ${e.rule.action.toString.toLowerCase} ${argv(e.command)}\n"
      }.mkString

  /** The rule's `reason` text, if any, followed by the mechanical explanation. */
  private def withReason(rule: Rule, mechanical: String): String =
    rule.reason match
      case Some(text) => s"$text ($mechanical)"
      case None       => mechanical

  /** Renders argv for reasons and logs; uncertain words are shown as `?`. */
  private def argv(cmd: SimpleCommand): String =
    cmd.words.map(w => if w.literal then w.text else "?").mkString(" ")
