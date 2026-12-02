package dev.capslock.meljudge.shell

enum ParseError:
  /** The command line itself is not valid bash. */
  case Unparseable(message: String)

  /** The parser backend failed; the command line may still be valid. */
  case ParserFailure(message: String)
