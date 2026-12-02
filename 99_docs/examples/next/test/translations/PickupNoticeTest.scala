package com.example
package translations

import dev.coilix.i18n.BundleTranslator
import dev.coilix.i18n.I18nSettings
import munit.CatsEffectSuite

class PickupNoticeTest extends CatsEffectSuite {
  private val settings = I18nSettings(locales = List("pl"), bundles = List("garage/messages"))

  test("tells the owner in their language with the plural form of the number of repairs") {
    BundleTranslator.load(settings, getClass.getClassLoader).map { translator =>
      val notice = PickupNotice(translator)
      assertEquals(notice.text("KR 1234", 1, Some("pl-PL,en;q=0.5")), "KR 1234 czeka na odbiór po 1 naprawie")
      assertEquals(notice.text("KR 1234", 3, Some("en-GB")), "KR 1234 is ready for pickup after 3 repairs")
      assertEquals(notice.text("KR 1234", 1, None), "KR 1234 is ready for pickup after 1 repair")
    }
  }
}
