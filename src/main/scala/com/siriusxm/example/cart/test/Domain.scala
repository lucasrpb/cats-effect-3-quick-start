package com.siriusxm.example.cart.test

object Domain {

  case class Product(title: String, price: BigDecimal)

  case class ShoppingCartItem(product: Product, quantity: Int)

  case class ShoppingCart(items: Seq[ShoppingCartItem]) {
    def addAll(products: Seq[ShoppingCartItem]): ShoppingCart =
      copy(items = items ++ products)

    lazy val subtotal: BigDecimal = items.map{item => item.product.price * item.quantity}.sum
      .setScale(2, BigDecimal.RoundingMode.HALF_UP)
    lazy val taxes: BigDecimal = (subtotal * 0.125d).setScale(2, BigDecimal.RoundingMode.HALF_UP)
    lazy val total: BigDecimal = (subtotal + taxes).setScale(2, BigDecimal.RoundingMode.HALF_UP)

  }

}
