package dev.capslock.meljudge.cli

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Paths, StandardOpenOption}

private[cli] object LogFile:

  /** Appends `text` to the log file at `path`, creating its parent
    * directories, or returns `text` for standard error when no log file is
    * set. Touches nothing when `text` is empty. Returns an error message when
    * the file cannot be written.
    */
  def write(path: Option[String], text: String): Either[String, String] =
    if text.isEmpty then Right("")
    else
      path match
        case None => Right(text)
        case Some(p) =>
          try
            val file = Paths.get(p)
            Option(file.getParent).foreach(Files.createDirectories(_))
            Files.write(
              file,
              text.getBytes(StandardCharsets.UTF_8),
              StandardOpenOption.CREATE,
              StandardOpenOption.APPEND,
            )
            Right("")
          catch case e: Exception => Left(s"$p: ${e.getMessage}")
