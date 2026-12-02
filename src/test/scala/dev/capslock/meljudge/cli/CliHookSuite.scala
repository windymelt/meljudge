package dev.capslock.meljudge.cli

import dev.capslock.meljudge.TempDirs
import dev.capslock.meljudge.cli.HookJson.{decisionOf, payload}

class CliHookSuite extends munit.FunSuite, TempDirs:
  private val fixedClock: () => Long = () => 1788491565000L // 2026-09-04T03:12:45Z

  private def run(stdin: String, args: String*): Output =
    Cli.run(() => stdin, args, env = Map.empty, clock = fixedClock)

  private val rules = """ask       prefix [git]
    |pass      prefix [git status, git diff]
    |block     prefix [rm -rf]
    |""".stripMargin

  tmp.test("deny names the command and the rule line") { dir =>
    val cfg = write(dir, "rules", rules)
    val out = run(payload("ls && rm -rf /tmp/x"), "--config", cfg.toString)
    assertEquals(decisionOf(out), ("deny", "meljudge: \"rm -rf /tmp/x\" matches block rule at line 3"))
    assertEquals(out.stderr, "")
  }

  tmp.test("ask names the command and the rule line") { dir =>
    val cfg = write(dir, "rules", rules)
    val out = run(payload("git status; git commit -m x"), "--config", cfg.toString)
    assertEquals(decisionOf(out), ("ask", "meljudge: \"git commit -m x\" matches ask rule at line 1"))
  }

  tmp.test("allow lists the pass rule lines") { dir =>
    val cfg = write(dir, "rules", rules)
    val out = run(payload("git status | head"), "--config", cfg.toString)
    // `head` is unmatched, so the line delegates.
    assertEquals(out, Output())
    val out2 = run(payload("git status && git diff"), "--config", cfg.toString)
    assertEquals(decisionOf(out2), ("allow", "meljudge: every command matches a pass rule (lines 2)"))
  }

  tmp.test("reason text precedes the mechanical explanation") { dir =>
    val cfg = write(dir, "rules", """block prefix [git push --force] reason "Push to a new branch instead."
      |ask   prefix [gh pr merge] reason "Merging needs a human."
      |pass  prefix [ls] reason "ignored for pass"
      |""".stripMargin)
    assertEquals(
      decisionOf(run(payload("git push --force"), "--config", cfg.toString)),
      ("deny", "meljudge: Push to a new branch instead. (\"git push --force\" matches block rule at line 1)"),
    )
    assertEquals(
      decisionOf(run(payload("gh pr merge 1"), "--config", cfg.toString)),
      ("ask", "meljudge: Merging needs a human. (\"gh pr merge 1\" matches ask rule at line 2)"),
    )
    assertEquals(decisionOf(run(payload("ls"), "--config", cfg.toString)), ("allow", "meljudge: every command matches a pass rule (lines 3)"))
  }

  tmp.test("uncertain words are rendered as ?") { dir =>
    val cfg = write(dir, "rules", rules)
    val out = run(payload("git push $REMOTE"), "--config", cfg.toString)
    assertEquals(decisionOf(out), ("ask", "meljudge: \"git push ?\" matches ask rule at line 1"))
  }

  tmp.test("delegate prints nothing") { dir =>
    val cfg = write(dir, "rules", rules)
    assertEquals(run(payload("ls"), "--config", cfg.toString), Output())
  }

  tmp.test("unparseable command line delegates with a note on stderr") { dir =>
    val cfg = write(dir, "rules", rules)
    val out = run(payload("echo 'unterminated"), "--config", cfg.toString)
    assertEquals(out.stdout, "")
    assert(out.stderr.startsWith("meljudge: cannot parse command line:"), out.stderr)
  }

  tmp.test("output is one JSON line") { dir =>
    val cfg = write(dir, "rules", rules)
    val out = run(payload("rm -rf x"), "--config", cfg.toString)
    assert(out.stdout.endsWith("\n"))
    assertEquals(out.stdout.trim.count(_ == '\n'), 0)
    assertEquals(ujson.read(out.stdout)("hookSpecificOutput")("hookEventName").str, "PreToolUse")
  }

  test("non-Bash tools and empty commands are ignored"):
    assertEquals(run(payload("rm -rf /", tool = "Read"), "--config", "/nonexistent"), Output())
    assertEquals(run(payload(""), "--config", "/nonexistent"), Output())
    assertEquals(run("""{"tool_name":"Bash"}""", "--config", "/nonexistent"), Output())

  test("undecodable input asks"):
    val (d, r) = decisionOf(run("not json", "--config", "/nonexistent"))
    assertEquals(d, "ask")
    assert(r.startsWith("meljudge: failed to decode hook input"), r)

  test("missing rule file asks"):
    assertEquals(
      decisionOf(run(payload("ls"), "--config", "/nonexistent/rules")),
      ("ask", "meljudge: rule file not found: /nonexistent/rules"),
    )

  tmp.test("broken rule file asks with the line") { dir =>
    val cfg = write(dir, "rules", "pass prefix [ls]\nblock all prefix [rm]\n")
    assertEquals(
      decisionOf(run(payload("ls"), "--config", cfg.toString)),
      ("ask", s"meljudge: rule file error ($cfg): line 2: all cannot be combined with other conditions"),
    )
  }

  test("invalid arguments ask"):
    assertEquals(decisionOf(run(payload("ls"), "--bogus")), ("ask", "meljudge: invalid arguments: Unexpected option: --bogus"))
    assertEquals(decisionOf(run(payload("ls"), "--config")), ("ask", "meljudge: invalid arguments: Missing value for option: --config"))

  test("--version"):
    assertEquals(run("", "--version"), Output(stdout = "meljudge version 0.0.1\n"))

  tmp.test("log rules append one line per adopted rule") { dir =>
    val log = dir.resolve("sub").resolve("audit.log")
    val cfg = write(dir, "rules", s"""set log "$log"
      |block log prefix [rm]
      |pass  log prefix [gh]
      |pass      prefix [gh pr]
      |""".stripMargin)
    val out = run(payload("gh auth status; gh pr list; rm x"), "--config", cfg.toString)
    assertEquals(decisionOf(out)._1, "deny")
    val lines = read(log)
    assertEquals(
      lines,
      "2026-09-04T03:12:45Z deny rule=3 pass gh auth status\n"
        + "2026-09-04T03:12:45Z deny rule=2 block rm x\n",
    )
    // A second invocation appends.
    run(payload("rm y"), "--config", cfg.toString)
    assertEquals(read(log).linesIterator.size, 3)
  }

  tmp.test("log goes to stderr when set log is absent") { dir =>
    val cfg = write(dir, "rules", "block log prefix [rm]\npass log prefix [ls]\n")
    val out = run(payload("ls; rm x"), "--config", cfg.toString)
    assertEquals(decisionOf(out)._1, "deny")
    assertEquals(
      out.stderr,
      "2026-09-04T03:12:45Z deny rule=2 pass ls\n"
        + "2026-09-04T03:12:45Z deny rule=1 block rm x\n",
    )
    val quiet = run(payload("pwd"), "--config", cfg.toString)
    assertEquals(quiet, Output())
  }

  tmp.test("unwritable log asks") { dir =>
    val blocker = write(dir, "file", "")
    val cfg = write(dir, "rules", s"""set log "$blocker/audit.log"
      |block log prefix [rm]
      |""".stripMargin)
    val (d, r) = decisionOf(run(payload("rm x"), "--config", cfg.toString))
    assertEquals(d, "ask")
    assert(r.startsWith("meljudge: cannot write log:"), r)
  }
