package com.siriusxm.example.cart.test

import cats.Parallel
import cats.effect.Async
import Domain.{Product, ShoppingCart, ShoppingCartItem}

trait ShoppingCartService[F[_]] {
  def addProducts(userId: String, products: Seq[(String, Int)]): F[Boolean]
  def get(userId: String): F[Option[ShoppingCart]]
}
