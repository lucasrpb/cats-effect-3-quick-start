package com.siriusxm.example.cart.test

import cats.effect.{Async, IO}
import com.siriusxm.example.cart.Domain.Product
import com.siriusxm.example.cart.Errors.{ProductNotFoundException, ProductQuantityShouldBeEqualOrGreatToZero}
import com.siriusxm.example.cart.{ProductService, ShoppingCartService, ShoppingCartServiceImpl}
import munit.CatsEffectSuite

class ShoppingCartServiceSuite extends CatsEffectSuite {

  val mockProductService: ProductService[IO] = new ProductService[IO] {
    val products = Map(
      "bread"  -> Product("bread",  BigDecimal("2.50")),
      "milk"   -> Product("milk",   BigDecimal("1.80")),
      "banana" -> Product("banana", BigDecimal("0.99")),
      "butter" -> Product("butter", BigDecimal("3.20")),
      "eggs"   -> Product("eggs",   BigDecimal("4.50"))
    )

    override def get[F[_]: Async](id: String): F[Option[Product]] =
      Async[F].pure(products.get(id))
  }

  def makeServices: IO[(ProductService[IO], ShoppingCartService[IO])] = {
    val productServiceIO = IO.pure(mockProductService)
    for {
      shoppingCartService <- ShoppingCartServiceImpl.create[IO](productServiceIO)
      productService      <- productServiceIO
    } yield (productService, shoppingCartService)
  }

  test("add single product and check subtotal, taxes and total") {
    makeServices.flatMap { case (_, shoppingCartService) =>
      for {
        _  <- shoppingCartService.addProducts("user-1", Seq("bread" -> 2))
        sc <- shoppingCartService.get("user-1")
      } yield {
        val cart = sc.get
        // bread: 2.50 * 2 = 5.00
        assertEquals(cart.subtotal, BigDecimal("5.00"))
        assertEquals(cart.taxes,    BigDecimal("0.63"))  // 5.00 * 0.125 = 0.625 -> 0.63
        assertEquals(cart.total,    BigDecimal("5.63"))
      }
    }
  }

  test("add multiple products in parallel and check subtotal, taxes and total") {
    makeServices.flatMap { case (_, shoppingCartService) =>
      val orders = Seq(
        "bread"  -> 2,  // 2.50 * 2 = 5.00
        "milk"   -> 3,  // 1.80 * 3 = 5.40
        "banana" -> 4,  // 0.99 * 4 = 3.96
        "butter" -> 1,  // 3.20 * 1 = 3.20
        "eggs"   -> 2   // 4.50 * 2 = 9.00
      )
      // subtotal = 26.56, taxes = 26.56 * 0.125 = 3.32, total = 29.88
      for {
        _  <- shoppingCartService.addProducts("user-1", orders)
        sc <- shoppingCartService.get("user-1")
      } yield {
        val cart = sc.get
        assertEquals(cart.subtotal, BigDecimal("26.56"))
        assertEquals(cart.taxes,    BigDecimal("3.32"))
        assertEquals(cart.total,    BigDecimal("29.88"))
      }
    }
  }

  test("add products in parallel across multiple users do not interfere") {
    makeServices.flatMap { case (_, shoppingCartService) =>
      val user1Orders = Seq("bread" -> 2, "milk" -> 1)   // 2.50*2 + 1.80*1 = 6.80
      val user2Orders = Seq("eggs"  -> 1, "butter" -> 2) // 4.50*1 + 3.20*2 = 10.90

      for {
        _ <- List(
          shoppingCartService.addProducts("user-1", user1Orders),
          shoppingCartService.addProducts("user-2", user2Orders)
        ).parSequence

        sc1 <- shoppingCartService.get("user-1")
        sc2 <- shoppingCartService.get("user-2")
      } yield {
        val cart1 = sc1.get
        assertEquals(cart1.subtotal, BigDecimal("6.80"))
        assertEquals(cart1.taxes,    BigDecimal("0.85"))  // 6.80 * 0.125 = 0.85
        assertEquals(cart1.total,    BigDecimal("7.65"))

        val cart2 = sc2.get
        assertEquals(cart2.subtotal, BigDecimal("10.90"))
        assertEquals(cart2.taxes,    BigDecimal("1.36"))  // 10.90 * 0.125 = 1.3625 -> 1.36
        assertEquals(cart2.total,    BigDecimal("12.26"))
      }
    }
  }

  test("fail when product does not exist") {
    makeServices.flatMap { case (_, shoppingCartService) =>
      shoppingCartService
        .addProducts("user-1", Seq("nonexistent" -> 1))
        .attempt
        .map { result =>
          assert(result.isLeft)
          assert(result.left.exists(_.isInstanceOf[ProductNotFoundException]))
        }
    }
  }

  test("fail when product quantity is negative") {
    makeServices.flatMap { case (_, shoppingCartService) =>
      shoppingCartService
        .addProducts("user-1", Seq("bread" -> -1))
        .attempt
        .map { result =>
          assert(result.isLeft)
          assert(result.left.exists(_.isInstanceOf[ProductQuantityShouldBeEqualOrGreatToZero]))
        }
    }
  }

  test("fail when product quantity is zero") {
    makeServices.flatMap { case (_, shoppingCartService) =>
      shoppingCartService
        .addProducts("user-1", Seq("bread" -> 0))
        .attempt
        .map { result =>
          assert(result.isLeft)
          assert(result.left.exists(_.isInstanceOf[ProductQuantityShouldBeEqualOrGreatToZero]))
        }
    }
  }

  test("fail when quantity is zero in a parallel batch across multiple users") {
    makeServices.flatMap { case (_, shoppingCartService) =>
      List(
        shoppingCartService.addProducts("user-1", Seq("bread" -> 0)).attempt,
        shoppingCartService.addProducts("user-2", Seq("eggs"  -> 2)).attempt
      ).parSequence.map { results =>
        assert(results.head.isLeft)
        assert(results.head.left.exists(_.isInstanceOf[ProductQuantityShouldBeEqualOrGreatToZero]))
        assert(results(1).isRight)
      }
    }
  }

}
