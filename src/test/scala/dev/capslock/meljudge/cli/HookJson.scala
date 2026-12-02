package dev.capslock.meljudge.cli

/** Hook payloads to feed to [[Cli.run]] and the decisions it prints. */
object HookJson:
  def payload(command: String, tool: String = "Bash"): String =
    ujson.write(ujson.Obj("tool_name" -> tool, "tool_input" -> ujson.Obj("command" -> command)))

  def decisionOf(out: Output): (String, String) =
    val o = ujson.read(out.stdout)("hookSpecificOutput")
    (o("permissionDecision").str, o("permissionDecisionReason").str)
