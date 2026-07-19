package granite.studio.frontend

import org.scalajs.dom
import io.circe.{Decoder, Encoder}
import io.circe.parser.decode
import io.circe.syntax.*
import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global
import scala.scalajs.js.Thenable.Implicits.*
import scala.scalajs.js

/** Thin fetch + circe-decode bridge from SDS/UI (Scala.js) to the GRANITE
  * Studio backend's JSON API. This is the only place the frontend talks to
  * the network -- every panel goes through here. POSTs include cookies
  * automatically (fetch's default credentials mode is same-origin), which
  * is how the session cookie AuthApi issues reaches the encryption decrypt
  * route -- the frontend never reads or forwards the cookie itself.
  */
object Http:
  private def decodeOrThrow[A: Decoder](url: String, text: String): A =
    decode[A](text) match
      case Right(a)  => a
      case Left(err) => throw new RuntimeException(s"decode error for $url: $err")

  def getJson[A: Decoder](url: String): Future[A] =
    dom.fetch(url).toFuture
      .flatMap(_.text().toFuture)
      .map(decodeOrThrow[A](url, _))

  def postJson[B: Encoder, A: Decoder](url: String, payload: B): Future[A] =
    val jsonText: String = payload.asJson.noSpaces
    val init = new dom.RequestInit {
      method = dom.HttpMethod.POST
      headers = js.Dictionary("Content-Type" -> "application/json")
      body = jsonText
    }
    dom.fetch(url, init).toFuture
      .flatMap(_.text().toFuture)
      .map(decodeOrThrow[A](url, _))

  def post[A: Decoder](url: String): Future[A] =
    val init = new dom.RequestInit { method = dom.HttpMethod.POST }
    dom.fetch(url, init).toFuture
      .flatMap(_.text().toFuture)
      .map(decodeOrThrow[A](url, _))
