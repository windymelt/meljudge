package dev.capslock.meljudge.cli

import java.nio.file.Files

import dev.capslock.meljudge.{Golden, TempDirs}
import dev.capslock.meljudge.cli.HookJson.{decisionOf, payload}

class DefaultRuleFileSuite extends munit.FunSuite, TempDirs:
  private def run(env: Map[String, String], stdin: String, args: String*): Output =
    Cli.run(() => stdin, args, env, clock = () => 0L)

  tmp.test("hook mode creates the default file and asks once") { dir =>
    val env = Map("HOME" -> dir.toString)
    val expected = dir.resolve(".config").resolve("meljudge").resolve("meljudge.conf")
    val first = run(env, payload("ls"))
    assertEquals(
      decisionOf(first),
      ("ask", s"meljudge: no rule file was found, so a default one that delegates everything was created at $expected; edit it to add rules"),
    )
    assertEquals(read(expected), Golden.template)
    // From now on the template applies: everything delegates.
    assertEquals(run(env, payload("ls")), Output())
    assertEquals(run(env, payload("rm -rf /")), Output())
  }

  tmp.test("XDG_CONFIG_HOME takes precedence for the created file") { dir =>
    val xdg = dir.resolve("xdg")
    val env = Map("XDG_CONFIG_HOME" -> xdg.toString, "HOME" -> dir.toString)
    run(env, payload("ls"))
    assert(Files.exists(xdg.resolve("meljudge").resolve("meljudge.conf")))
    assert(Files.notExists(dir.resolve(".config")))
  }

  tmp.test("a missing --config file is never created") { dir =>
    val explicit = dir.resolve("mine.conf")
    val out = run(Map("HOME" -> dir.toString), payload("ls"), "--config", explicit.toString)
    assertEquals(decisionOf(out), ("ask", s"meljudge: rule file not found: $explicit"))
    assert(Files.notExists(explicit))
    assert(Files.notExists(dir.resolve(".config")))
  }

  tmp.test("plain and check report the creation on stderr and proceed") { dir =>
    val env = Map("HOME" -> dir.toString)
    val expected = dir.resolve(".config").resolve("meljudge").resolve("meljudge.conf")
    val plain = run(env, "", "--plain", "ls")
    assertEquals(plain.exitCode, 3)
    assertEquals(plain.stderr, s"meljudge: no rule file was found; created a default one at $expected\n")
    assert(plain.stdout.startsWith("delegate:"), plain.stdout)
    Files.delete(expected)
    val check = run(env, "", "--check")
    assertEquals(check, Output(stdout = s"ok: $expected (1 rules)\n", stderr = s"meljudge: no rule file was found; created a default one at $expected\n"))
    assertEquals(run(env, "", "--check").stderr, "")
  }

  tmp.test("a failure to create the default file asks") { dir =>
    // HOME points at a regular file, so the directory cannot be created.
    val file = dir.resolve("file")
    Files.write(file, Array.empty[Byte])
    val (d, r) = decisionOf(run(Map("HOME" -> file.toString), payload("ls")))
    assertEquals(d, "ask")
    assert(r.startsWith("meljudge: cannot create rule file"), r)
  }
