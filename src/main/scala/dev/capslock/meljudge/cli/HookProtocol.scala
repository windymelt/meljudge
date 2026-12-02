package dev.capslock.meljudge.cli

/** Input and output of the Claude Code PreToolUse hook. See docs/rules.md,
  * "Hook protocol".
  */
private[cli] object HookProtocol:

  /** Returns the Bash command line, or `None` when the hook input is not a
    * Bash invocation and must be delegated.
    */
  def decode(body: String): Either[String, Option[String]] =
    try
      val json = ujson.read(body)
      val toolName = json.obj.get("tool_name").flatMap(_.strOpt)
      val command = json.obj.get("tool_input").flatMap(_.objOpt).flatMap(_.get("command")).flatMap(_.strOpt)
      Right(
        if toolName.contains("Bash") then command.filter(_.nonEmpty)
        else None,
      )
    catch case e: Exception => Left(e.getMessage)

  def decision(name: String, reason: String): Output =
    val json = ujson.Obj(
      "hookSpecificOutput" -> ujson.Obj(
        "hookEventName" -> "PreToolUse",
        "permissionDecision" -> name,
        "permissionDecisionReason" -> s"meljudge: $reason",
      ),
    )
    Output(stdout = ujson.write(json) + "\n")

  def ask(reason: String): Output = decision("ask", reason)
