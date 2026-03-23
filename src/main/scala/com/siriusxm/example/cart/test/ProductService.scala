package com.siriusxm.example.cart.test

import Domain.Product
import cats.effect.Async

trait ProductService[F[_]] {
  def get[F[_]: Async](id: String): F[Option[Product]]
}
