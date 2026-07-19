package granite.kernel.surfaces

import java.nio.charset.StandardCharsets

/** Bytes plus an encoding -- the base case of every surface (PROMPT.md SS2):
  * "Text is bytes plus an encoding." Every other surface (JSON, XML, XLSX,
  * PDF) layers a grammar on top of a byte/encoding pair like this one.
  */
object TextEncoding:
  def encode(s: String): Array[Byte] = s.getBytes(StandardCharsets.UTF_8)
  def decode(bytes: Array[Byte]): String = new String(bytes, StandardCharsets.UTF_8)
