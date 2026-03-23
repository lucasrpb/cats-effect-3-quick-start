package com.siriusxm.example.cart.test

import cats.effect.{IO, IOApp}
import com.siriusxm.example.cart.test.Domain.Product
import io.circe.Decoder
import io.circe.generic.semiauto._

object Main extends IOApp.Simple {
  val BASE_URL = "https://raw.githubusercontent.com/siriusxm/shopping-cart-test-data/main"

  implicit val productDecoder: Decoder[Product] = deriveDecoder[Product]

  val productService = ProductServiceImpl.create[IO]()
  val shoppingCarService = ShoppingCartServiceImpl.create[IO](productService)

  def run: IO[Unit] = {
    for {
      shoppingCartService <- shoppingCarService

      _ <- shoppingCartService.addProducts("user-1", Seq("bread" -> 2))
      _ <- shoppingCartService.addProducts("user-1", Seq("eggs" -> 1))

      sc <- shoppingCartService.get("user-1")

      _ <- sc match {
        case None => IO.println("no shopping cart!")
        case Some(s) => IO.println(s"subtotal: ${s.subtotal} taxes: ${s.taxes} total: ${s.total}")
      }

    } yield ()
  }
}
