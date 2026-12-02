package dev.capslock.meljudge

/** Outputs captured from the binary built at 4c8a0ee, kept byte for byte. */
object Golden:
  val help: String =
    """Usage: meljudge [--config <PATH>] [--version] [--plain] [--check] [<CMD>...]

PreToolUse hook for Claude Code. Without --plain or --check, reads a hook payload on standard input. See docs/rules.md for the rule language.

Options and flags:
    --help
        Display this help text.
    --config <PATH>
        Rule file. Default: $XDG_CONFIG_HOME/meljudge/meljudge.conf, else ~/.config/meljudge/meljudge.conf.
    --version
        Print the version and exit.
    --plain
        Judge CMD (or standard input when CMD is omitted or -) and print the decision with the rule adopted for each command. Exit 0 allow, 1 ask, 2 deny, 3 delegate.
    --check
        Load the rule file and report errors. Exit 0 ok, 65 error.
"""

  val template: String =
    """# meljudge rule file. Generated because none existed; edit freely.
#
# A rule is: ACTION [log] CONDITION... [reason "TEXT"]
#   ACTION    := pass | block | ask | delegate
#   CONDITION := all | (prefix | has | exact) [CMD, CMD...]
# Rules are evaluated per command and the last matching rule wins, so put
# broad rules first and specific ones last. Example:
#
#   ask       prefix [git, gh]
#   pass      prefix [git status, git diff, git log]
#   block     prefix [gh auth token, rm -rf]
#   block     prefix [git push --force] reason "Push to a new branch instead."
#
# Full reference: https://github.com/windymelt/meljudge/blob/main/docs/rules.md

delegate all
"""
