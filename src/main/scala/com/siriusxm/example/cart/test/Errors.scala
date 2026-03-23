package com.siriusxm.example.cart.test

object Errors {

  case class ProductNotFoundException(name: String) extends Exception(s"Product ${name} not found!")
  case class ProductQuantityShouldBeEqualOrGreatToZero(names: Seq[String])
    extends Exception(s"Product quantities for these products ${names} should be equal or greater than 1!")

}
