package com.siriusxm.example.cart.test

import cats.effect.Async
import cats.effect.std.MapRef
import cats.implicits.{catsSyntaxParallelTraverse1, toFlatMapOps}
import cats.syntax.all._
import cats.{Monad, Parallel}
import Domain.{ShoppingCart, ShoppingCartItem}
import Errors.{ProductNotFoundException, ProductQuantityShouldBeEqualOrGreatToZero}

class ShoppingCartServiceImpl[F[_]: Async: Parallel] private (
                                            carts: MapRef[F, String, Option[ShoppingCart]],
                                            productService: F[ProductService[F]],
                                          ) extends ShoppingCartService[F] {

  override def addProducts(userId: String, products: Seq[(String, Int)]): F[Boolean] = {
    val search = products.filter(_._2 <= 0).map(_._1)

    if(search.nonEmpty) {
      return Async[F].raiseError(ProductQuantityShouldBeEqualOrGreatToZero(search))
    }

    products.parTraverse { case (name, quantity) =>
      for {
        service <- productService
        product <- service.get(name).flatMap(
          _.liftTo[F](ProductNotFoundException(s"Product not found: $name"))
        )
      } yield ShoppingCartItem(product, quantity)
    }.flatMap { items =>
      carts(userId).modify {
        case None =>
          val updated = ShoppingCart(items)
          Some(updated) -> true

        case Some(cart) =>
          val updated = cart.addAll(items)
          Some(updated) -> true
      }
    }
  }

  override def get(userId: String): F[Option[ShoppingCart]] = {
    carts(userId).get
  }
}

object ShoppingCartServiceImpl {
  def create[F[_]: Async: Parallel](productService: F[ProductService[F]]): F[ShoppingCartService[F]] =
    Monad[F].map(
      MapRef.ofConcurrentHashMap[F, String, ShoppingCart]()
    ) { carts =>
      new ShoppingCartServiceImpl[F](carts, productService)
    }
}

