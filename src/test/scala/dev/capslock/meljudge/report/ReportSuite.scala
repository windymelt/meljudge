package dev.capslock.meljudge.report

import dev.capslock.meljudge.judge.{Judge, Verdict}
import dev.capslock.meljudge.rule.RuleParser
import dev.capslock.meljudge.shell.{SimpleCommand, Word}

class ReportSuite extends munit.FunSuite:
  private def verdict(rules: String, words: String*): Verdict =
    RuleParser.parse(rules) match
      case Right(rs) => Judge.judge(rs, Vector(SimpleCommand(words.toVector.map(Word.lit))))
      case Left(err) => fail(s"parse failed: $err")

  test("log lines carry the clock time as a UTC timestamp"):
    val v = verdict("block log prefix [rm]\n", "rm", "x")
    assertEquals(Report.logLines(v, () => 0L), "1970-01-01T00:00:00Z deny rule=1 block rm x\n")
    assertEquals(Report.logLines(v, () => 951868799000L), "2000-02-29T23:59:59Z deny rule=1 block rm x\n")
    assertEquals(Report.logLines(v, () => 1788491565000L), "2026-09-04T03:12:45Z deny rule=1 block rm x\n")

  test("no log lines and no clock reading when nothing is logged"):
    val v = verdict("block prefix [rm]\n", "rm", "x")
    assertEquals(Report.logLines(v, () => fail("clock must not be read")), "")
