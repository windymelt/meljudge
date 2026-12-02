package dev.capslock.meljudge.rulefile

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, NoSuchFileException, Path, Paths, StandardOpenOption}

import dev.capslock.meljudge.rule.{RuleParser, RuleSet}

/** Result of loading the rule file; `created` reports that the default file
  * did not exist and was generated.
  */
final case class Loaded(path: Path, rules: RuleSet, created: Boolean)

object RuleFile:

  /** Resolves, reads, and parses the rule file. The default file is created
    * from [[template]] when it does not exist; a file named by `--config` is
    * not.
    */
  def load(configFlag: Option[String], env: Map[String, String]): Either[String, Loaded] =
    for
      path <- resolveConfigPath(configFlag, env)
      created <- if configFlag.isEmpty && Files.notExists(path) then createDefault(path).map(_ => true) else Right(false)
      source <- readRules(path)
      rules <- RuleParser.parse(source).left.map(err => s"rule file error ($path): $err")
    yield Loaded(path, rules, created)

  private def resolveConfigPath(flag: Option[String], env: Map[String, String]): Either[String, Path] =
    flag match
      case Some(p) => Right(Paths.get(p))
      case None =>
        env.get("XDG_CONFIG_HOME").filter(_.nonEmpty) match
          case Some(xdg) => Right(Paths.get(xdg, "meljudge", "meljudge.conf"))
          case None =>
            env.get("HOME").filter(_.nonEmpty) match
              case Some(home) => Right(Paths.get(home, ".config", "meljudge", "meljudge.conf"))
              case None       => Left("cannot resolve rule file path: neither XDG_CONFIG_HOME nor HOME is set")

  private def readRules(path: Path): Either[String, String] =
    try Right(new String(Files.readAllBytes(path), StandardCharsets.UTF_8))
    catch
      case _: NoSuchFileException => Left(s"rule file not found: $path")
      case e: Exception           => Left(s"cannot read rule file $path: ${e.getMessage}")

  private def createDefault(path: Path): Either[String, Unit] =
    try
      Option(path.getParent).foreach(Files.createDirectories(_))
      Files.write(path, template.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE_NEW)
      Right(())
    catch case e: Exception => Left(s"cannot create rule file $path: ${e.getMessage}")

  private val template: String =
    """# meljudge rule file. Generated because none existed; edit freely.
      |#
      |# A rule is: ACTION [log] CONDITION... [reason "TEXT"]
      |#   ACTION    := pass | block | ask | delegate
      |#   CONDITION := all | (prefix | has | exact) [CMD, CMD...]
      |# Rules are evaluated per command and the last matching rule wins, so put
      |# broad rules first and specific ones last. Example:
      |#
      |#   ask       prefix [git, gh]
      |#   pass      prefix [git status, git diff, git log]
      |#   block     prefix [gh auth token, rm -rf]
      |#   block     prefix [git push --force] reason "Push to a new branch instead."
      |#
      |# Full reference: https://github.com/windymelt/meljudge/blob/main/docs/rules.md
      |
      |delegate all
      |""".stripMargin
