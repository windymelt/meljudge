package dev.capslock.meljudge.rulefile

import dev.capslock.meljudge.TempDirs
import dev.capslock.meljudge.rule.{Action, Condition, Rule}

class RuleFileSuite extends munit.FunSuite, TempDirs:

  tmp.test("rule file path resolution") { dir =>
    val p = dir.resolve("missing.conf")
    assertEquals(RuleFile.load(Some(p.toString), Map("HOME" -> "/h")), Left(s"rule file not found: $p"))
    assertEquals(
      RuleFile.load(None, Map("XDG_CONFIG_HOME" -> s"$dir/xdg", "HOME" -> s"$dir/h")).map(_.path.toString),
      Right(s"$dir/xdg/meljudge/meljudge.conf"),
    )
    assertEquals(
      RuleFile.load(None, Map("XDG_CONFIG_HOME" -> "", "HOME" -> s"$dir/h2")).map(_.path.toString),
      Right(s"$dir/h2/.config/meljudge/meljudge.conf"),
    )
    assertEquals(RuleFile.load(None, Map.empty), Left("cannot resolve rule file path: neither XDG_CONFIG_HOME nor HOME is set"))
  }

  tmp.test("the template is a valid rule file with a single delegate all") { dir =>
    val loaded = RuleFile.load(None, Map("HOME" -> dir.toString)).fold(fail(_), identity)
    assertEquals(
      loaded.rules.rules,
      Vector(Rule(Action.Delegate, false, Vector(Condition.All), read(loaded.path).linesIterator.size)),
    )
  }
