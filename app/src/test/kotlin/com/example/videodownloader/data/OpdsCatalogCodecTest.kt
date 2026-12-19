package com.example.videodownloader.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpdsCatalogCodecTest {

  @Test
  fun normalizeAndDeriveName_handleDomainsAndBlankNames() {
    assertEquals("https://standardebooks.org/feeds/opds", OpdsCatalogCodec.normalizeUrl("standardebooks.org/feeds/opds"))
    assertNull(OpdsCatalogCodec.normalizeUrl("not a url"))
    assertEquals("standardebooks.org", OpdsCatalogCodec.deriveName("  ", "https://www.standardebooks.org/feeds/opds"))
    assertEquals("My Library", OpdsCatalogCodec.deriveName("  My Library ", "https://example.com/opds"))
  }

  @Test
  fun encodeDecode_roundTripsAndDeduplicatesByUrl() {
    val items =
      listOf(
        OpdsCatalogEntry(id = "1", name = "Standard Ebooks", url = "https://standardebooks.org/feeds/opds", enabled = true),
        OpdsCatalogEntry(id = "2", name = "Feedbooks", url = "https://catalog.feedbooks.com/catalog/index.atom", enabled = false),
      )
    val decoded = OpdsCatalogCodec.decode(OpdsCatalogCodec.encode(items))
    assertEquals(2, decoded.size)
    assertEquals("Standard Ebooks", decoded[0].name)
    assertTrue(decoded[0].enabled)
    assertEquals("Feedbooks", decoded[1].name)
    assertFalse(decoded[1].enabled)
  }

  @Test
  fun migrateIfNeeded_convertsLegacySingleUrlOnlyWhenListEmpty() {
    val migrated = OpdsCatalogCodec.migrateIfNeeded(emptyList(), "https://example.com/opds.xml")
    assertEquals(1, migrated.size)
    assertEquals("example.com", migrated[0].name)
    assertEquals("https://example.com/opds.xml", migrated[0].url)

    val existing = listOf(OpdsCatalogEntry(id = "x", name = "Custom", url = "https://custom.org/opds"))
    assertEquals(existing, OpdsCatalogCodec.migrateIfNeeded(existing, "https://example.com/opds.xml"))
  }

  @Test
  fun backupCodec_roundTripsMultipleOpdsCatalogs() {
    val catalogs =
      listOf(
        OpdsCatalogEntry(id = "a", name = "Cat A", url = "https://a.example/opds", enabled = true),
        OpdsCatalogEntry(id = "b", name = "Cat B", url = "https://b.example/opds", enabled = false),
      )
    val decoded = requireNotNull(AppBackupCodec.decode(AppBackupCodec.encode(AppBackupSnapshot(opdsCatalogs = catalogs))))
    assertEquals(2, decoded.opdsCatalogs.size)
    assertEquals("Cat A", decoded.opdsCatalogs[0].name)
    assertTrue(decoded.opdsCatalogs[0].enabled)
    assertEquals("Cat B", decoded.opdsCatalogs[1].name)
    assertFalse(decoded.opdsCatalogs[1].enabled)
  }
}
