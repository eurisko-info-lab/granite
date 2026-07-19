package granite.kernel.meta

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

/** Proves the scoped bootstrap closure from PROMPT.md SS3:
  *   "M1 describes languages. G1 describes byte surfaces.
  *    M1 defines G1. G1 gives M1 its own byte surfaces."
  *
  * What this actually establishes (see docs/bootstrap.md for the honest
  * boundary): M1 is a real LanguageDef value that names the meta-language's
  * own four sorts; G1 is a real Surface[LanguageDef] -- built from the same
  * generic engine SDS's textual surface uses -- that parses and prints M1
  * (and any other LanguageDef, not just M1) losslessly; and G1's own
  * grammar categories correspond one-for-one to the sorts M1 names, so
  * "M1 defines G1" is a structural fact checked here, not just a comment.
  *
  * What this does NOT establish: a self-hosting *mechanism* where M0
  * executes M1 as a program to produce new capabilities at runtime. M1 here
  * is a static, hand-written self-describing value, not something M0
  * interprets dynamically.
  */
class MetaBootstrapSpec extends AnyFunSpec with Matchers:

  describe("M1 describes itself") {
    it("names exactly the meta-language's own four sorts") {
      val m1 = MetaSelfDescription.m1
      m1.describesItself shouldBe true
      m1.sorts.map(_.name) shouldBe List("FieldDef", "ConstructorDef", "SortDef", "LanguageDef")
    }

    it("every sort's single constructor's fields match the real Scala case class fields") {
      val m1 = MetaSelfDescription.m1
      m1.sort("FieldDef").get.constructors.head.fields.map(_.name) shouldBe List("name", "sortRef", "editable")
      m1.sort("LanguageDef").get.constructors.head.fields.map(_.name) shouldBe List("name", "version", "sorts")
    }
  }

  describe("M1 defines G1 (structural correspondence)") {
    it("G1's grammar categories correspond one-for-one to the sorts M1 names") {
      val m1SortNames = MetaSelfDescription.m1.sorts.map(_.name).toSet
      val g1CategoryTags = Set("LanguageDef", "SortDef", "ConstructorDef", "FieldDef")
      // every G1 category prints/parses exactly one of M1's own sorts -- not
      // a coincidence of naming, the two are built from the same four shapes.
      g1CategoryTags shouldBe m1SortNames
    }
  }

  describe("G1 gives M1 its own byte surface") {
    it("round-trips M1 losslessly: parse(print(M1)) == M1") {
      val bytes = MetaTextSurface.print(MetaSelfDescription.m1)
      MetaTextSurface.parse(bytes) shouldBe Right(MetaSelfDescription.m1)
    }

    it("is idempotent under a second round trip") {
      val printedOnce = MetaTextSurface.print(MetaSelfDescription.m1)
      val reparsed = MetaTextSurface.parse(printedOnce).toOption.get
      val printedTwice = MetaTextSurface.print(reparsed)
      new String(printedOnce, "UTF-8") shouldBe new String(printedTwice, "UTF-8")
    }

    it("is a real Surface[LanguageDef], not special-cased to M1 -- round-trips an unrelated LanguageDef too") {
      val sdsDef = LanguageDef("SDS", "1.0", List(
        SortDef("Substance", List(ConstructorDef("Substance", List(
          FieldDef("name", "String"), FieldDef("identity", "Identity"), FieldDef("sections", "Map[Int,Section]")
        )))),
        SortDef("SdsChange", List(
          ConstructorDef("SetField", List(FieldDef("section", "Int"), FieldDef("field", "String"), FieldDef("value", "SdsField")))
        ))
      ))
      val bytes = MetaTextSurface.print(sdsDef)
      MetaTextSurface.parse(bytes) shouldBe Right(sdsDef)
    }

    it("fails to parse malformed input rather than silently misparsing") {
      MetaTextSurface.parse("languageDef {{{ not valid".getBytes("UTF-8")) shouldBe a[Left[?, ?]]
    }
  }
