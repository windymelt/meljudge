package dev.capslock.meljudge.cli

import java.nio.file.Files

import dev.capslock.meljudge.{Golden, TempDirs}

class CliTerminalSuite extends munit.FunSuite, TempDirs:
  private def run(stdin: String, args: String*): Output =
    Cli.run(() => stdin, args, env = Map.empty, clock = () => 0L)

  private val rules = """ask       prefix [git]
    |pass      prefix [git status, git diff]
    |pass log  prefix [gh pr create]
    |block     prefix [rm -rf]
    |""".stripMargin

  tmp.test("plain prints the decision and a per-command table") { dir =>
    val cfg = write(dir, "rules", rules)
    val out = run("", "--config", cfg.toString, "--plain", "git status && rm -rf /tmp/x; ls")
    assertEquals(
      out.stdout,
      "deny: \"rm -rf /tmp/x\" matches block rule at line 4\n"
        + "  pass       line 2   git status\n"
        + "  block      line 4   rm -rf /tmp/x\n"
        + "  -          -        ls\n",
    )
    assertEquals(out.stderr, "")
    assertEquals(out.exitCode, 2)
  }

  tmp.test("plain shows the reason text on the first line") { dir =>
    val cfg = write(dir, "rules", """block prefix [rm -rf] reason "Delete by hand."
      |""".stripMargin)
    val out = run("", "--config", cfg.toString, "--plain", "rm -rf x")
    assertEquals(out.stdout.linesIterator.next(), "deny: Delete by hand. (\"rm -rf x\" matches block rule at line 1)")
  }

  tmp.test("plain exit codes follow the decision") { dir =>
    val cfg = write(dir, "rules", rules)
    assertEquals(run("", "--config", cfg.toString, "--plain", "git status").exitCode, 0)
    assertEquals(run("", "--config", cfg.toString, "--plain", "git commit").exitCode, 1)
    assertEquals(run("", "--config", cfg.toString, "--plain", "rm -rf x").exitCode, 2)
    val d = run("", "--config", cfg.toString, "--plain", "ls")
    assertEquals(d.exitCode, 3)
    assertEquals(d.stdout, "delegate: no decision; the normal permission flow applies\n  -          -        ls\n")
  }

  tmp.test("plain joins arguments and falls back to stdin with a notice") { dir =>
    val cfg = write(dir, "rules", rules)
    val fromArgs = run("", "--config", cfg.toString, "--plain", "git", "status")
    assertEquals(fromArgs.exitCode, 0)
    val notices = new StringBuilder
    val fromStdin = Cli.run(() => "git status\n", Seq("--plain", "--config", cfg.toString), Map.empty, () => 0L, notice = s => notices ++= s)
    assertEquals(fromStdin, fromArgs)
    assertEquals(notices.toString, "meljudge: CMD is empty; reading the command line from standard input\n")
    val dash = Cli.run(() => "git status\n", Seq("--plain", "-", "--config", cfg.toString), Map.empty, () => 0L, notice = s => notices ++= s)
    assertEquals(dash, fromArgs)
    // The notice is emitted before stdin is read.
    var order = Vector.empty[String]
    Cli.run(() => { order :+= "read"; "ls" }, Seq("--plain", "--config", cfg.toString), Map.empty, () => 0L, notice = _ => order :+= "notice")
    assertEquals(order, Vector("notice", "read"))
    // With CMD given, nothing is announced.
    assertEquals(run("", "--config", cfg.toString, "--plain", "ls").stderr, "")
  }

  tmp.test("plain shows log rules but writes no log") { dir =>
    val log = dir.resolve("audit.log")
    val cfg = write(dir, "rules", s"set log \"$log\"\n$rules")
    val out = run("", "--config", cfg.toString, "--plain", "gh pr create")
    assertEquals(out.stdout.linesIterator.toVector(1), "  pass log   line 4   gh pr create")
    assertEquals(out.stderr, "")
    assert(!Files.exists(log))
  }

  tmp.test("plain reports errors on stderr with sysexits codes") { dir =>
    val broken = write(dir, "broken", "block prefix rm\n")
    val e = run("", "--config", broken.toString, "--plain", "ls")
    assertEquals(e.exitCode, 65)
    assert(e.stderr.startsWith(s"meljudge: rule file error ($broken): line 1: syntax error"), e.stderr)
    assertEquals(e.stdout, "")
    val cfg = write(dir, "rules", rules)
    val u = run("", "--config", cfg.toString, "--plain", "echo 'x")
    assertEquals(u.exitCode, 65)
    assert(u.stderr.startsWith("meljudge: cannot parse command line:"), u.stderr)
    val missing = run("", "--config", "/nonexistent", "--plain", "ls")
    assertEquals((missing.exitCode, missing.stderr), (65, "meljudge: rule file not found: /nonexistent\n"))
  }

  tmp.test("plain uses the configured shfmt path") { dir =>
    val cfg = write(dir, "rules", "set shfmt /nonexistent/shfmt\nblock all\n")
    val out = run("", "--config", cfg.toString, "--plain", "ls")
    assertEquals(out.exitCode, 69)
    assert(out.stderr.startsWith("meljudge: parser failure:"), out.stderr)
  }

  tmp.test("check reports ok with the rule count") { dir =>
    val cfg = write(dir, "rules", rules)
    assertEquals(run("", "--check", "--config", cfg.toString), Output(stdout = s"ok: $cfg (4 rules)\n"))
  }

  tmp.test("check reports errors with exit 65") { dir =>
    val cfg = write(dir, "rules", "set log a\nset log b\n")
    assertEquals(
      run("", "--check", "--config", cfg.toString),
      Output(stderr = s"meljudge: rule file error ($cfg): line 2: setting log is set twice\n", exitCode = 65),
    )
    assertEquals(run("", "--check", "--config", "/nonexistent").exitCode, 65)
  }

  test("argument errors in terminal modes exit 64"):
    assertEquals(
      run("", "--plain", "--check"),
      Output(stderr = "meljudge: invalid arguments: --plain and --check cannot be combined\nTry 'meljudge --help'.\n", exitCode = 64),
    )
    assertEquals(run("", "--check", "--plain").exitCode, 64)
    assertEquals(run("", "--check", "stray").exitCode, 64)
    assertEquals(run("", "--plain", "--bogus").exitCode, 64)

  test("single-dash arguments are rejected unless after --"):
    assertEquals(run("", "--plain", "-n").exitCode, 64)
    assert(run("", "--plain", "-n").stderr.contains("Unexpected option: -n"))
    assert(run("", "--plain", "-n").stderr.endsWith("Try 'meljudge --help'.\n"))
    val hook = run("""{"tool_name":"Bash","tool_input":{"command":"ls"}}""", "-v")
    assertEquals(hook.exitCode, 0)
    assert(hook.stdout.contains("Unexpected option: -v"), hook.stdout)

  tmp.test("-- passes a dash-leading command line to plain") { dir =>
    val cfg = write(dir, "rules", "block prefix [-n]\n")
    val out = run("", "--config", cfg.toString, "--plain", "--", "-n", "x")
    assertEquals(out.exitCode, 2)
    assertEquals(out.stdout.linesIterator.next(), "deny: \"-n x\" matches block rule at line 1")
  }

  test("--help prints usage and must be the only argument"):
    assertEquals(run("", "--help"), Output(stdout = Golden.help))
    assertEquals(run("", "--check", "--help").exitCode, 64)
    assertEquals(run("", "--help", "--bogus").exitCode, 64)

  tmp.test("stdin is not read unless the mode needs it") { dir =>
    val cfg = write(dir, "rules", rules)
    val untouched: () => String = () => fail("stdin must not be read")
    def runNoStdin(args: String*) = Cli.run(untouched, args, env = Map.empty, clock = () => 0L)
    assertEquals(runNoStdin("--help").exitCode, 0)
    assertEquals(runNoStdin("--version").exitCode, 0)
    assertEquals(runNoStdin("--bogus").exitCode, 0) // hook-mode argument error asks without reading
    assertEquals(runNoStdin("--plain", "-n").exitCode, 64)
    assertEquals(runNoStdin("--check", "--config", cfg.toString).exitCode, 0)
    assertEquals(runNoStdin("--config", cfg.toString, "--plain", "git", "status").exitCode, 0)
  }

  test("stray positional arguments in hook mode ask"):
    val out = run("""{"tool_name":"Bash","tool_input":{"command":"ls"}}""", "stray")
    assertEquals(out.exitCode, 0)
    assert(out.stdout.contains("\"ask\""), out.stdout)
    assert(out.stdout.contains("unexpected argument: stray"), out.stdout)
