package com.siriusxm.example.cart.test

import Domain.Product
import io.circe.Decoder
import io.circe.generic.semiauto.deriveDecoder
import org.http4s.ember.client.EmberClientBuilder
import cats.effect._
import cats.syntax.all._
import org.http4s.circe.CirceEntityCodec._

class ProductServiceImpl[F[_]: Async] private () extends ProductService[F] {
  val BASE_URL = "https://raw.githubusercontent.com/siriusxm/shopping-cart-test-data/main"

  implicit protected val productDecoder: Decoder[Product] = deriveDecoder[Product]

  override def get[F[_]: Async](name: String): F[Option[Product]] = {
    EmberClientBuilder.default[F].build.use { client =>
      val uri = s"$BASE_URL/$name.json"
      client.expect[Product](uri).map(Some(_))
    }
  }
}

object ProductServiceImpl {
  def create[F[_]: Async](): F[ProductService[F]] = {
    Async[F].pure(new ProductServiceImpl[F]())
  }
}

